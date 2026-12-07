package com.jobtracker.service.credits;

import com.jobtracker.exception.InsufficientCreditsException;
import com.jobtracker.model.CreditAccount;
import com.jobtracker.model.CreditTransaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/**
 * AI credits: every account starts with trial credits, gets a monthly allowance that resets, and
 * pays for each AI action when it runs. A failed action is refunded.
 *
 * <p>Balances change only through conditional single-document updates, so two requests at once
 * can't spend the same credits twice, and a period can't be reset twice.
 */
@Service
public class CreditService {

    private static final Logger log = LoggerFactory.getLogger(CreditService.class);
    private static final int MAX_ATTEMPTS = 25;

    private final MongoTemplate mongo;
    private final CreditSettings settings;
    private final Clock clock;
    private final java.util.Map<String, Boolean> unlimitedCache = new java.util.concurrent.ConcurrentHashMap<>();

    public record CostView(String action, String key, String label, int credits) {}

    /** Public prices: what the free plan includes and what each AI action costs. */
    public record Pricing(boolean enabled, int welcomeCredits, int freeMonthly, List<CostView> costs) {}

    public Pricing pricing() {
        return new Pricing(settings.isEnabled(), settings.getTrial(), settings.getFreeMonthly(), costViews());
    }

    private List<CostView> costViews() {
        return Arrays.stream(AiAction.values())
                .map(x -> new CostView(x.name(), x.key(), x.label(), cost(x)))
                .toList();
    }

    public record Summary(boolean enabled, boolean unlimited, Plan plan, int total, int monthlyCredits, int monthlyAllowance,
                          int bonusCredits, Instant periodEnd, List<CostView> costs,
                          List<CreditTransaction> recent) {}

    @Autowired
    public CreditService(MongoTemplate mongo, CreditSettings settings) {
        this(mongo, settings, Clock.systemUTC());
    }

    CreditService(MongoTemplate mongo, CreditSettings settings, Clock clock) {
        this.mongo = mongo;
        this.settings = settings;
        this.clock = clock;
    }

    /** Charges nothing and keeps no accounts: for tests, and for running without credits. */
    public static CreditService disabled() {
        CreditSettings off = new CreditSettings();
        off.setEnabled(false);
        return new CreditService(null, off);
    }

    public int cost(AiAction action) {
        return settings.cost(action);
    }

    /**
     * Runs an AI action, charging its price first. If the action throws, the credits are given back
     * and the error is passed on. Throws {@link InsufficientCreditsException} if the balance is too low.
     */
    public <T> T spend(String userId, AiAction action, Supplier<T> work) {
        if (!settings.isEnabled()) return work.get();
        CreditTransaction charge = charge(userId, action);
        AiUsageMeter.start();
        T result;
        try {
            result = work.get();
        } catch (RuntimeException e) {
            AiUsageMeter.stop();
            refund(charge);
            throw e;
        }
        AiUsageMeter.Usage usage = AiUsageMeter.stop();
        if (charge != null) {
            mongo.updateFirst(Query.query(Criteria.where("_id").is(charge.getId())),
                    new Update().set("model", usage.model())
                            .set("promptTokens", usage.promptTokens())
                            .set("completionTokens", usage.completionTokens()),
                    CreditTransaction.class);
        }
        return result;
    }

    /** The user's account, created with trial credits on first use and with the monthly credits reset if due. */
    public CreditAccount account(String userId) {
        Instant now = clock.instant();
        CreditAccount existing = mongo.findById(userId, CreditAccount.class);
        if (existing == null) existing = create(userId, now);
        return rollPeriod(existing, now);
    }

    public Summary summary(String userId) {
        CreditAccount a = account(userId);
        List<CostView> costs = costViews();
        List<CreditTransaction> recent = mongo.find(Query.query(Criteria.where("userId").is(userId))
                .with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(30), CreditTransaction.class);
        return new Summary(settings.isEnabled(), isUnlimited(userId), a.getPlan(), a.getMonthlyCredits() + a.getBonusCredits(),
                a.getMonthlyCredits(), settings.monthly(a.getPlan()), a.getBonusCredits(), a.getPeriodEnd(),
                costs, recent);
    }

    // ---------------------------------------------------------------------------------------

    private CreditAccount create(String userId, Instant now) {
        Instant periodEnd = now.atZone(ZoneOffset.UTC).plusMonths(1).toInstant();
        var result = mongo.upsert(Query.query(Criteria.where("_id").is(userId)),
                new Update().setOnInsert("plan", Plan.FREE)
                        .setOnInsert("monthlyCredits", settings.getFreeMonthly())
                        .setOnInsert("bonusCredits", settings.getTrial())
                        .setOnInsert("periodEnd", periodEnd)
                        .setOnInsert("createdAt", now),
                CreditAccount.class);
        if (result.getUpsertedId() != null) {        // we created it (not a request running alongside)
            record(userId, CreditTransaction.Type.TRIAL, null, settings.getTrial(), 0, 0, null, now);
            record(userId, CreditTransaction.Type.MONTHLY, null, settings.getFreeMonthly(), 0, 0, null, now);
        }
        return mongo.findById(userId, CreditAccount.class);
    }

    /** Resets the monthly credits if the period is over. Only one request wins the reset. */
    private CreditAccount rollPeriod(CreditAccount a, Instant now) {
        if (a.getPeriodEnd() != null && a.getPeriodEnd().isAfter(now)) return a;
        Instant end = a.getPeriodEnd() == null ? now : a.getPeriodEnd();
        while (!end.isAfter(now)) end = end.atZone(ZoneOffset.UTC).plusMonths(1).toInstant();
        int allowance = settings.monthly(a.getPlan());
        CreditAccount updated = mongo.findAndModify(
                Query.query(Criteria.where("_id").is(a.getUserId()).and("periodEnd").is(a.getPeriodEnd())),
                new Update().set("monthlyCredits", allowance).set("periodEnd", end),
                FindAndModifyOptions.options().returnNew(true), CreditAccount.class);
        if (updated == null) return mongo.findById(a.getUserId(), CreditAccount.class);  // someone else reset it
        record(a.getUserId(), CreditTransaction.Type.MONTHLY, null, allowance, 0, 0, null, now);
        return updated;
    }

    /**
     * Adds purchased credits to the never-expiring balance. Call once per paid order: the caller
     * guarantees that (see RazorpayService.verify).
     */
    public CreditAccount grantPurchase(String userId, int credits, String orderId) {
        account(userId);                                   // make sure the account exists
        CreditAccount a = mongo.findAndModify(Query.query(Criteria.where("_id").is(userId)),
                new Update().inc("bonusCredits", credits),
                FindAndModifyOptions.options().returnNew(true), CreditAccount.class);
        CreditTransaction t = record(userId, CreditTransaction.Type.PURCHASE, null, credits, 0, credits, null, clock.instant());
        mongo.updateFirst(Query.query(Criteria.where("_id").is(t.getId())), new Update().set("orderId", orderId),
                CreditTransaction.class);
        return a;
    }

    /** Whether the account is on the unlimited list (credits.unlimited), by user ID or email. */
    public boolean isUnlimited(String userId) {
        List<String> list = settings.getUnlimited() == null ? List.of()
                : settings.getUnlimited().stream().map(String::strip).filter(x -> !x.isEmpty()).toList();
        if (list.isEmpty() || userId == null) return false;
        Boolean known = unlimitedCache.get(userId);
        if (known != null) return known;
        boolean result;
        if (list.stream().anyMatch(userId::equalsIgnoreCase)) {
            result = true;
        } else {
            org.bson.Document user = mongo.findById(userId, org.bson.Document.class, "users");
            if (user == null) return false;                       // not signed up yet: check again later
            String email = user.getString("email");
            result = email != null && list.stream().anyMatch(email.strip()::equalsIgnoreCase);
        }
        unlimitedCache.put(userId, result);
        return result;
    }

    /**
     * Takes the action's price, monthly credits first. Returns null when the action is free.
     * Unlimited accounts pay nothing, but get a zero-credit record so their token use is measured.
     */
    private CreditTransaction charge(String userId, AiAction action) {
        int cost = cost(action);
        if (cost == 0) return null;
        if (isUnlimited(userId)) {
            return record(userId, CreditTransaction.Type.CHARGE, action.name(), 0, 0, 0, null, clock.instant());
        }
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            CreditAccount a = account(userId);
            int available = a.getMonthlyCredits() + a.getBonusCredits();
            if (available < cost) throw new InsufficientCreditsException(cost, available, a.getPeriodEnd());

            int fromMonthly = Math.min(a.getMonthlyCredits(), cost);
            int fromBonus = cost - fromMonthly;
            // Only applies if the balances are still what we read; otherwise read again and retry.
            Query unchanged = Query.query(Criteria.where("_id").is(userId)
                    .and("monthlyCredits").is(a.getMonthlyCredits())
                    .and("bonusCredits").is(a.getBonusCredits())
                    .and("periodEnd").is(a.getPeriodEnd()));
            var result = mongo.updateFirst(unchanged,
                    new Update().inc("monthlyCredits", -fromMonthly).inc("bonusCredits", -fromBonus),
                    CreditAccount.class);
            if (result.getModifiedCount() == 1) {
                return record(userId, CreditTransaction.Type.CHARGE, action.name(), -cost,
                        fromMonthly, fromBonus, null, clock.instant());
            }
        }
        throw new IllegalStateException("Your credit balance is busy; please try again.");
    }

    private void refund(CreditTransaction charge) {
        if (charge == null || charge.getCredits() == 0) return;
        try {
            mongo.updateFirst(Query.query(Criteria.where("_id").is(charge.getUserId())),
                    new Update().inc("monthlyCredits", charge.getFromMonthly()).inc("bonusCredits", charge.getFromBonus()),
                    CreditAccount.class);
            record(charge.getUserId(), CreditTransaction.Type.REFUND, charge.getAction(), -charge.getCredits(),
                    charge.getFromMonthly(), charge.getFromBonus(), charge.getId(), clock.instant());
        } catch (RuntimeException e) {
            log.error("Couldn't refund charge {} for user {}", charge.getId(), charge.getUserId(), e);
        }
    }

    private CreditTransaction record(String userId, CreditTransaction.Type type, String action, int credits,
                                     int fromMonthly, int fromBonus, String chargeId, Instant at) {
        CreditTransaction t = new CreditTransaction();
        t.setUserId(userId);
        t.setType(type);
        t.setAction(action);
        t.setCredits(credits);
        t.setFromMonthly(fromMonthly);
        t.setFromBonus(fromBonus);
        t.setChargeId(chargeId);
        t.setCreatedAt(at);
        return mongo.insert(t);
    }
}
