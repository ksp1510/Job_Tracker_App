package com.jobtracker.service.credits;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Adds up the tokens of the OpenAI calls made on this thread while an AI action runs, so each
 * charge records what it really cost. Calls outside an action (e.g. embeddings) aren't counted.
 */
public final class AiUsageMeter {

    public record Usage(String model, long promptTokens, long completionTokens) {}

    private static final ThreadLocal<Usage> CURRENT = new ThreadLocal<>();

    private AiUsageMeter() {}

    static void start() {
        CURRENT.set(new Usage(null, 0, 0));
    }

    /** The totals since start(), and stops counting. */
    static Usage stop() {
        Usage u = CURRENT.get();
        CURRENT.remove();
        return u == null ? new Usage(null, 0, 0) : u;
    }

    /** Records an OpenAI response's "usage" block, if an action is running. */
    public static void record(JsonNode response) {
        Usage u = CURRENT.get();
        if (u == null || response == null) return;
        JsonNode usage = response.path("usage");
        String model = response.path("model").asText(null);
        CURRENT.set(new Usage(model != null ? model : u.model(),
                u.promptTokens() + usage.path("prompt_tokens").asLong(0),
                u.completionTokens() + usage.path("completion_tokens").asLong(0)));
    }
}
