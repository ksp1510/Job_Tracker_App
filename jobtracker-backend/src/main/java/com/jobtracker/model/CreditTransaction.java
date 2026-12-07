package com.jobtracker.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** One change to a credit balance: a grant, a charge for an AI action, or a refund when it failed. */
@Data
@Document(collection = "credit_transactions")
@CompoundIndex(name = "user_time", def = "{'userId': 1, 'createdAt': -1}")
public class CreditTransaction {
    public enum Type { TRIAL, MONTHLY, CHARGE, REFUND, PURCHASE }

    @Id
    private String id;
    private String userId;
    private Type type;
    /** The AI action, for charges and refunds (an AiAction name). */
    private String action;
    /** Signed: positive for grants and refunds, negative for charges. */
    private int credits;
    /** How a charge split between monthly and bonus credits, so a refund puts them back. */
    private int fromMonthly;
    private int fromBonus;
    /** For a refund, the charge it reverses. */
    private String chargeId;
    /** For a purchase, our payment order. */
    private String orderId;
    /** What the AI call actually used, recorded after a successful charge. */
    private String model;
    private Long promptTokens;
    private Long completionTokens;
    private Instant createdAt;
}
