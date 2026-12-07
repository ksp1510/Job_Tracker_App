package com.jobtracker.service.credits;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtracker.exception.InsufficientCreditsException;
import com.jobtracker.model.CreditAccount;
import com.jobtracker.model.CreditTransaction;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs against the local MongoDB (like the other database tests), in its own throwaway database. */
class CreditServiceTest {

    private static MongoClient client;
    private static MongoTemplate mongo;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-01T10:00:00Z"));
    private CreditService credits;

    @BeforeAll
    static void connect() {
        String uri = System.getenv().getOrDefault("MONGODB_URI", "mongodb://localhost:27017/jt_test");
        client = MongoClients.create(uri.replaceAll("/[^/?]*(\\?|$)", "/$1"));
        mongo = new MongoTemplate(client, "jt_credits_test");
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
        s.setTrial(20);
        s.setFreeMonthly(10);
        s.setProMonthly(300);
        s.setCosts(Map.of("cover-letter", 4));
        credits = new CreditService(mongo, s, clock);
    }

    private List<CreditTransaction> history(String user) {
        return mongo.find(Query.query(Criteria.where("userId").is(user)), CreditTransaction.class);
    }

    @Test
    void newAccountsGetTrialAndMonthlyCreditsOnce() {
        CreditAccount a = credits.account("u1");
        credits.account("u1");
        assertThat(a.getPlan()).isEqualTo(Plan.FREE);
        assertThat(a.getBonusCredits()).isEqualTo(20);
        assertThat(a.getMonthlyCredits()).isEqualTo(10);
        assertThat(a.getPeriodEnd()).isEqualTo(Instant.parse("2027-01-01T10:00:00Z"));
        assertThat(history("u1")).extracting(CreditTransaction::getType)
                .containsExactlyInAnyOrder(CreditTransaction.Type.TRIAL, CreditTransaction.Type.MONTHLY);
    }

    @Test
    void spendsMonthlyCreditsFirstThenBonusAndRecordsTokens() throws Exception {
        var response = new ObjectMapper().readTree(
                "{\"model\":\"gpt-5-mini\",\"usage\":{\"prompt_tokens\":1200,\"completion_tokens\":300}}");
        for (int i = 0; i < 3; i++) {                       // 3 x 4 = 12: all 10 monthly, then 2 bonus
            credits.spend("u1", AiAction.COVER_LETTER, () -> { AiUsageMeter.record(response); return "ok"; });
        }
        CreditAccount a = credits.account("u1");
        assertThat(a.getMonthlyCredits()).isEqualTo(0);
        assertThat(a.getBonusCredits()).isEqualTo(18);
        CreditTransaction charge = history("u1").stream()
                .filter(t -> t.getType() == CreditTransaction.Type.CHARGE).findFirst().orElseThrow();
        assertThat(charge.getCredits()).isEqualTo(-4);
        assertThat(charge.getAction()).isEqualTo("COVER_LETTER");
        assertThat(charge.getModel()).isEqualTo("gpt-5-mini");
        assertThat(charge.getPromptTokens()).isEqualTo(1200);
        assertThat(charge.getCompletionTokens()).isEqualTo(300);
    }

    @Test
    void refusesWhenTooFewCreditsWithoutChangingTheBalance() {
        credits.account("u1");
        mongo.updateFirst(Query.query(Criteria.where("_id").is("u1")),
                new org.springframework.data.mongodb.core.query.Update().set("monthlyCredits", 1).set("bonusCredits", 2),
                CreditAccount.class);
        AtomicInteger ran = new AtomicInteger();
        assertThatThrownBy(() -> credits.spend("u1", AiAction.COVER_LETTER, ran::incrementAndGet))
                .isInstanceOf(InsufficientCreditsException.class)
                .satisfies(e -> {
                    assertThat(((InsufficientCreditsException) e).getNeeded()).isEqualTo(4);
                    assertThat(((InsufficientCreditsException) e).getAvailable()).isEqualTo(3);
                });
        assertThat(ran).hasValue(0);
        CreditAccount a = credits.account("u1");
        assertThat(a.getMonthlyCredits() + a.getBonusCredits()).isEqualTo(3);
    }

    @Test
    void failedActionsAreRefundedToTheSameBuckets() {
        credits.spend("u1", AiAction.COVER_LETTER, () -> "ok");      // monthly 10 -> 6
        credits.spend("u1", AiAction.COVER_LETTER, () -> "ok");      // monthly 6 -> 2
        assertThatThrownBy(() -> credits.spend("u1", AiAction.COVER_LETTER, () -> {   // 2 monthly + 2 bonus
            throw new IllegalStateException("AI down");
        })).hasMessage("AI down");
        CreditAccount a = credits.account("u1");
        assertThat(a.getMonthlyCredits()).isEqualTo(2);
        assertThat(a.getBonusCredits()).isEqualTo(20);
        CreditTransaction refund = history("u1").stream()
                .filter(t -> t.getType() == CreditTransaction.Type.REFUND).findFirst().orElseThrow();
        assertThat(refund.getCredits()).isEqualTo(4);
        assertThat(refund.getChargeId()).isNotNull();
    }

    @Test
    void monthlyCreditsResetOnceWhenThePeriodEnds() {
        credits.spend("u1", AiAction.COVER_LETTER, () -> "ok");      // monthly 10 -> 6
        clock.set(Instant.parse("2027-03-15T00:00:00Z"));             // more than two periods later
        CreditAccount a = credits.account("u1");
        credits.account("u1");
        assertThat(a.getMonthlyCredits()).isEqualTo(10);
        assertThat(a.getBonusCredits()).isEqualTo(20);                // bonus credits don't expire
        assertThat(a.getPeriodEnd()).isEqualTo(Instant.parse("2027-04-01T10:00:00Z"));
        assertThat(history("u1").stream().filter(t -> t.getType() == CreditTransaction.Type.MONTHLY)).hasSize(2);
    }

    @Test
    void parallelRequestsNeverSpendMoreThanTheBalance() throws Exception {
        credits.account("u1");                                         // 30 credits, cover letter costs 4
        ExecutorService pool = Executors.newFixedThreadPool(12);
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger refused = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            futures.add(pool.submit(() -> {
                try {
                    credits.spend("u1", AiAction.COVER_LETTER, () -> "ok");
                    ok.incrementAndGet();
                } catch (InsufficientCreditsException e) {
                    refused.incrementAndGet();
                }
            }));
        }
        for (Future<?> f : futures) f.get();
        pool.shutdown();
        CreditAccount a = credits.account("u1");
        assertThat(ok.get()).isEqualTo(7);                             // 7 x 4 = 28 of 30
        assertThat(refused.get()).isEqualTo(17);
        assertThat(a.getMonthlyCredits() + a.getBonusCredits()).isEqualTo(2);
    }

    @Test
    void unlimitedAccountsPayNothingButUsageIsStillRecorded() {
        mongo.getCollection("users").insertOne(new org.bson.Document("_id", "owner").append("email", "Owner@Example.com"));
        CreditSettings s = new CreditSettings();
        s.setUnlimited(List.of(" owner@example.com ", ""));
        CreditService owned = new CreditService(mongo, s, clock);

        for (int i = 0; i < 20; i++) owned.spend("owner", AiAction.RESUME_PROFILE, () -> "ok");     // 100 credits' worth
        assertThatThrownBy(() -> owned.spend("owner", AiAction.RESUME_PROFILE, () -> {
            throw new IllegalStateException("AI down");
        })).hasMessage("AI down");

        CreditAccount a = owned.account("owner");
        assertThat(a.getMonthlyCredits() + a.getBonusCredits()).isEqualTo(60);    // untouched: default 50 welcome + 10 monthly
        assertThat(owned.summary("owner").unlimited()).isTrue();
        assertThat(history("owner").stream().filter(t -> t.getType() == CreditTransaction.Type.CHARGE))
                .hasSize(21).allMatch(t -> t.getCredits() == 0);
        assertThat(history("owner").stream().filter(t -> t.getType() == CreditTransaction.Type.REFUND)).isEmpty();
        assertThat(owned.isUnlimited("someone-else")).isFalse();
    }

    @Test
    void disabledCreditsChargeNothing() {
        assertThat(CreditService.disabled().spend("u1", AiAction.COVER_LETTER, () -> "free")).isEqualTo("free");
        assertThat(mongo.findById("u1", CreditAccount.class)).isNull();
    }

    static final class MutableClock extends Clock {
        private Instant now;
        MutableClock(Instant now) { this.now = now; }
        void set(Instant i) { now = i; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
