package com.jobtracker.service.billing;

import com.fasterxml.jackson.databind.JsonNode;
import com.jobtracker.exception.PaymentProviderException;
import com.jobtracker.exception.ResourceNotFoundException;
import com.jobtracker.model.CreditAccount;
import com.jobtracker.model.PaymentOrder;
import com.jobtracker.service.credits.CreditService;
import com.jobtracker.service.credits.CreditSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Credit packs paid through Razorpay Standard Checkout: we create a Razorpay order for a pack at
 * our own price, the browser pays in Razorpay's popup, and we add the credits once the payment's
 * signature checks out. The key secret stays on the server.
 */
@Service
public class RazorpayService {

    private static final Logger log = LoggerFactory.getLogger(RazorpayService.class);

    private final MongoTemplate mongo;
    private final CreditService credits;
    private final CreditSettings settings;
    private final WebClient.Builder webClientBuilder;
    private final String keyId;
    private final String keySecret;
    private final String baseUrl;

    public record PackView(String id, int credits, long price, String currency) {}

    /** What the browser needs to open Razorpay's checkout for an order. */
    public record CheckoutOrder(String keyId, String orderId, long amount, String currency, String packId, int credits) {}

    public record PaymentResult(String status, int creditsAdded, int total) {}

    public RazorpayService(MongoTemplate mongo, CreditService credits, CreditSettings settings,
                           WebClient.Builder webClientBuilder,
                           @Value("${razorpay.key-id:}") String keyId,
                           @Value("${razorpay.key-secret:}") String keySecret,
                           @Value("${razorpay.base-url:https://api.razorpay.com}") String baseUrl) {
        this.mongo = mongo;
        this.credits = credits;
        this.settings = settings;
        this.webClientBuilder = webClientBuilder;
        this.keyId = keyId == null ? "" : keyId.strip();
        this.keySecret = keySecret == null ? "" : keySecret.strip();
        this.baseUrl = baseUrl;
    }

    /** True when both keys are set; otherwise packs aren't offered. */
    public boolean isConfigured() {
        return !keyId.isEmpty() && !keySecret.isEmpty() && settings.isEnabled();
    }

    public List<PackView> packs() {
        if (!isConfigured()) return List.of();
        return settings.getPacks().stream()
                .filter(p -> p.getId() != null && p.getCredits() > 0 && p.getPrice() >= 100)
                .map(p -> new PackView(p.getId(), p.getCredits(), p.getPrice(), p.getCurrency()))
                .toList();
    }

    /** Creates a Razorpay order for a pack. The price comes from our settings, never from the browser. */
    public CheckoutOrder createOrder(String userId, String packId) {
        if (!isConfigured()) throw new IllegalArgumentException("Buying credits isn't available right now.");
        PackView pack = packs().stream().filter(p -> p.id().equals(packId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Choose one of the credit packs."));

        PaymentOrder order = new PaymentOrder();
        order.setUserId(userId);
        order.setPackId(pack.id());
        order.setCredits(pack.credits());
        order.setAmount(pack.price());
        order.setCurrency(pack.currency());
        order.setCreatedAt(Instant.now());
        order = mongo.insert(order);

        Map<String, Object> body = Map.of(
                "amount", pack.price(),
                "currency", pack.currency(),
                "receipt", order.getId(),                         // max 40 characters; Mongo IDs are 24
                "notes", Map.of("userId", userId, "packId", pack.id()));
        JsonNode created;
        try {
            created = webClientBuilder.clone().baseUrl(baseUrl)
                    .defaultHeaders(h -> h.setBasicAuth(keyId, keySecret))
                    .build()
                    .post().uri("/v1/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(Duration.ofSeconds(20));
        } catch (WebClientResponseException e) {
            mongo.remove(order);
            if (e.getStatusCode().value() == 401) {
                // Not passed on as 401: the app would treat that as the user's session expiring.
                throw new PaymentProviderException("Payments aren't set up correctly. Please try again later.", e);
            }
            throw new PaymentProviderException("Razorpay couldn't start the payment. Please try again.", e);
        } catch (RuntimeException e) {
            mongo.remove(order);
            throw new PaymentProviderException("Couldn't reach Razorpay. Please try again.", e);
        }
        String providerOrderId = created == null ? null : created.path("id").asText(null);
        if (providerOrderId == null) {
            mongo.remove(order);
            throw new PaymentProviderException("Razorpay didn't return an order. Please try again.", null);
        }
        mongo.updateFirst(Query.query(Criteria.where("_id").is(order.getId())),
                new Update().set("providerOrderId", providerOrderId), PaymentOrder.class);
        return new CheckoutOrder(keyId, providerOrderId, pack.price(), pack.currency(), pack.id(), pack.credits());
    }

    /**
     * Checks a completed payment and adds the pack's credits. The signature is
     * HMAC-SHA256(orderId + "|" + paymentId) with our key secret; anything else is rejected
     * without marking the order paid. Safe to call twice: credits are added only once.
     */
    public PaymentResult verify(String userId, String orderId, String paymentId, String signature) {
        if (isBlank(orderId) || isBlank(paymentId) || isBlank(signature)) {
            throw new IllegalArgumentException("The payment details are incomplete.");
        }
        if (!isConfigured()) throw new IllegalArgumentException("Buying credits isn't available right now.");
        PaymentOrder order = mongo.findOne(Query.query(Criteria.where("providerOrderId").is(orderId)
                .and("userId").is(userId)), PaymentOrder.class);
        if (order == null) throw new ResourceNotFoundException("Payment order not found");

        if (!signatureMatches(orderId, paymentId, signature, keySecret)) {
            log.warn("Razorpay signature mismatch for order {} (user {})", orderId, userId);
            throw new IllegalArgumentException("We couldn't confirm this payment. If you were charged, contact us.");
        }

        PaymentOrder paid = mongo.findAndModify(
                Query.query(Criteria.where("_id").is(order.getId()).and("status").is(PaymentOrder.Status.CREATED)),
                new Update().set("status", PaymentOrder.Status.PAID).set("paymentId", paymentId).set("paidAt", Instant.now()),
                FindAndModifyOptions.options().returnNew(true), PaymentOrder.class);
        if (paid == null) {                                            // already confirmed earlier
            CreditAccount a = credits.account(userId);
            return new PaymentResult("PAID", 0, a.getMonthlyCredits() + a.getBonusCredits());
        }
        CreditAccount a = credits.grantPurchase(userId, paid.getCredits(), paid.getId());
        return new PaymentResult("PAID", paid.getCredits(), a.getMonthlyCredits() + a.getBonusCredits());
    }

    static boolean signatureMatches(String orderId, String paymentId, String signature, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = HexFormat.of().formatHex(
                    mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    signature.strip().toLowerCase().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
