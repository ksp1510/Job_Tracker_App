package com.jobtracker.service.credits;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Credit amounts and prices, from the "credits" settings. */
@Data
@Component
@ConfigurationProperties(prefix = "credits")
public class CreditSettings {
    /** When off, AI actions are free and nothing is charged (for self-hosting). */
    private boolean enabled = true;
    /** One-time credits for every new account. They never expire. */
    private int trial = 50;
    /** Credits each month on the Free plan; unused ones don't carry over. */
    private int freeMonthly = 10;
    /** Credits each month on the Pro plan. */
    private int proMonthly = 300;
    /**
     * Accounts that use AI without credits, e.g. the owner's: emails or user IDs. They're never
     * charged, though their usage is still recorded and the daily limits still apply.
     */
    private List<String> unlimited = new ArrayList<>();
    /** Price overrides by action key, e.g. cover-letter: 3. */
    private Map<String, Integer> costs = new HashMap<>();

    /** Credit packs for sale (one-time purchases). Prices are in the currency's smallest unit (paise). */
    private List<Pack> packs = new ArrayList<>();

    @Data
    public static class Pack {
        private String id;
        private int credits;
        private long price;
        private String currency = "INR";
    }

    public int cost(AiAction action) {
        Integer c = costs.get(action.key());
        return c == null || c < 0 ? action.defaultCost() : c;
    }

    public int monthly(Plan plan) {
        return plan == Plan.PRO ? proMonthly : freeMonthly;
    }
}
