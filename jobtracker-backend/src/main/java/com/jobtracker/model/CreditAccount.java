package com.jobtracker.model;

import com.jobtracker.service.credits.Plan;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** A user's AI credits: this period's monthly credits plus bonus credits (trial, packs) that never expire. */
@Data
@Document(collection = "credit_accounts")
public class CreditAccount {
    @Id
    private String userId;
    private Plan plan = Plan.FREE;
    /** Left from this period's monthly allowance; reset at periodEnd. Spent first. */
    private int monthlyCredits;
    /** Trial and purchased credits, which never expire. */
    private int bonusCredits;
    /** When the monthly credits next reset. */
    private Instant periodEnd;
    private Instant createdAt;
}
