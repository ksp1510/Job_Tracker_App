package com.jobtracker.controller;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.jobtracker.service.billing.RazorpayService;
import com.jobtracker.service.credits.CreditService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/billing")
@RequiredArgsConstructor
public class BillingController {

    private final RazorpayService razorpay;
    private final CreditService credits;

    /** Public (no sign-in): the free plan, AI action costs and the packs for sale. */
    public record PublicPricing(CreditService.Pricing credits, List<RazorpayService.PackView> packs) {}

    @GetMapping("/pricing")
    public ResponseEntity<PublicPricing> pricing() {
        return ResponseEntity.ok(new PublicPricing(credits.pricing(), razorpay.packs()));
    }

    public record OrderRequest(String packId) {}

    /** The fields Razorpay's checkout hands back after a successful payment, as it names them. */
    public record VerifyRequest(@JsonProperty("razorpay_order_id") String orderId,
                                @JsonProperty("razorpay_payment_id") String paymentId,
                                @JsonProperty("razorpay_signature") String signature) {}

    /** Credit packs for sale; empty when payments aren't set up. */
    @GetMapping("/packs")
    public ResponseEntity<List<RazorpayService.PackView>> packs() {
        return ResponseEntity.ok(razorpay.packs());
    }

    @PostMapping("/razorpay/orders")
    public ResponseEntity<RazorpayService.CheckoutOrder> createOrder(@RequestBody OrderRequest request, Authentication auth) {
        return ResponseEntity.ok(razorpay.createOrder(auth.getName(), request == null ? null : request.packId()));
    }

    @PostMapping("/razorpay/verify")
    public ResponseEntity<RazorpayService.PaymentResult> verify(@RequestBody VerifyRequest request, Authentication auth) {
        if (request == null) throw new IllegalArgumentException("The payment details are incomplete.");
        return ResponseEntity.ok(razorpay.verify(auth.getName(), request.orderId(), request.paymentId(), request.signature()));
    }
}
