package com.jobtracker.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** A credit pack purchase: created before checkout, marked PAID once the payment's signature checks out. */
@Data
@Document(collection = "payment_orders")
public class PaymentOrder {
    public enum Status { CREATED, PAID }

    @Id
    private String id;
    @Indexed
    private String userId;
    private String provider = "RAZORPAY";
    /** The provider's order ID (Razorpay "order_…"). */
    @Indexed(unique = true, sparse = true)
    private String providerOrderId;
    private String packId;
    private int credits;
    /** In the currency's smallest unit (paise). */
    private long amount;
    private String currency;
    private Status status = Status.CREATED;
    private String paymentId;
    private Instant createdAt;
    private Instant paidAt;
}
