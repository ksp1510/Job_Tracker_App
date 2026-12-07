package com.jobtracker.service.billing;

import com.jobtracker.exception.ResourceNotFoundException;
import com.jobtracker.model.CreditAccount;
import com.jobtracker.model.CreditTransaction;
import com.jobtracker.model.PaymentOrder;
import com.jobtracker.service.credits.CreditService;
import com.jobtracker.service.credits.CreditSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.web.reactive.function.client.WebClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Against the local MongoDB, in a throwaway database. No calls to Razorpay. */
class RazorpayVerifyTest {

    private static final String SECRET = "test-secret";
    private static MongoClient client;
    private static MongoTemplate mongo;
    private RazorpayService razorpay;
    private CreditService credits;

    @BeforeAll
    static void connect() {
        client = MongoClients.create("mongodb://localhost:27017");
        mongo = new MongoTemplate(client, "jt_razorpay_test");
    }

    @AfterAll
    static void cleanUp() {
        mongo.getDb().drop();
        client.close();
    }

    @BeforeEach
    void fresh() {
        mongo.getDb().drop();
        CreditSettings s = new CreditSettings();
        CreditSettings.Pack pack = new CreditSettings.Pack();
        pack.setId("pack-50");
        pack.setCredits(50);
        pack.setPrice(9900);
        s.setPacks(List.of(pack));
        credits = new CreditService(mongo, s);
        razorpay = new RazorpayService(mongo, credits, s, WebClient.builder(), "rzp_test_x", SECRET, "http://unused");
    }

    private void order(String user, String providerOrderId) {
        PaymentOrder o = new PaymentOrder();
        o.setUserId(user);
        o.setProviderOrderId(providerOrderId);
        o.setPackId("pack-50");
        o.setCredits(50);
        o.setAmount(9900);
        o.setCurrency("INR");
        o.setCreatedAt(Instant.now());
        mongo.insert(o);
    }

    private static String sign(String text) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void aGenuinePaymentAddsThePackOnceEvenIfConfirmedTwice() throws Exception {
        order("u1", "order_1");
        String sig = sign("order_1|pay_1");
        var first = razorpay.verify("u1", "order_1", "pay_1", sig);
        var second = razorpay.verify("u1", "order_1", "pay_1", sig);

        assertThat(first.creditsAdded()).isEqualTo(50);
        assertThat(first.total()).isEqualTo(110);              // 50 welcome + 10 monthly + 50 bought
        assertThat(second.creditsAdded()).isZero();
        CreditAccount a = credits.account("u1");
        assertThat(a.getBonusCredits()).isEqualTo(100);
        assertThat(mongo.find(Query.query(Criteria.where("type").is("PURCHASE")), CreditTransaction.class))
                .singleElement().satisfies(t -> assertThat(t.getOrderId()).isNotNull());
        PaymentOrder o = mongo.findOne(Query.query(Criteria.where("providerOrderId").is("order_1")), PaymentOrder.class);
        assertThat(o.getStatus()).isEqualTo(PaymentOrder.Status.PAID);
        assertThat(o.getPaymentId()).isEqualTo("pay_1");
    }

    @Test
    void aWrongSignatureIsRejectedAndNothingIsMarkedPaid() throws Exception {
        order("u1", "order_1");
        assertThatThrownBy(() -> razorpay.verify("u1", "order_1", "pay_1", sign("order_1|pay_other")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(mongo.findOne(Query.query(Criteria.where("providerOrderId").is("order_1")), PaymentOrder.class)
                .getStatus()).isEqualTo(PaymentOrder.Status.CREATED);
        assertThat(mongo.findById("u1", CreditAccount.class)).isNull();     // no credits touched
    }

    @Test
    void someoneElsesOrderCantBeConfirmed() throws Exception {
        order("u1", "order_1");
        assertThatThrownBy(() -> razorpay.verify("u2", "order_1", "pay_1", sign("order_1|pay_1")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void missingFieldsAreRejected() {
        assertThatThrownBy(() -> razorpay.verify("u1", "order_1", "", "sig"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void packsAreHiddenUntilTheKeysAreSet() {
        CreditSettings s = new CreditSettings();
        RazorpayService unset = new RazorpayService(mongo, credits, s, WebClient.builder(), "", "", "http://unused");
        assertThat(unset.isConfigured()).isFalse();
        assertThat(unset.packs()).isEmpty();
        assertThat(razorpay.packs()).extracting(RazorpayService.PackView::id).containsExactly("pack-50");
    }
}
