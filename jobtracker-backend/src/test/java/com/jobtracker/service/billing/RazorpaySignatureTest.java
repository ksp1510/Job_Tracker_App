package com.jobtracker.service.billing;

import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;

class RazorpaySignatureTest {

    private static String sign(String text, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void acceptsOnlyTheSignatureForThisOrderAndPayment() throws Exception {
        String good = sign("order_A|pay_B", "test-secret");
        assertThat(RazorpayService.signatureMatches("order_A", "pay_B", good, "test-secret")).isTrue();
        assertThat(RazorpayService.signatureMatches("order_A", "pay_B", good.toUpperCase(), "test-secret")).isTrue();
        assertThat(RazorpayService.signatureMatches("order_A", "pay_C", good, "test-secret")).isFalse();   // other payment
        assertThat(RazorpayService.signatureMatches("order_X", "pay_B", good, "test-secret")).isFalse();   // other order
        assertThat(RazorpayService.signatureMatches("order_A", "pay_B", good, "other-secret")).isFalse();
        assertThat(RazorpayService.signatureMatches("order_A", "pay_B", "", "test-secret")).isFalse();
    }
}
