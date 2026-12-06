package com.jobtracker.service;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

/** Defensive readers for JSON answers from the model: trimmed, length-capped, never null lists. */
final class AiJson {

    private AiJson() {
    }

    static String text(JsonNode n, int max) {
        if (n == null || !n.isTextual() || n.asText().isBlank()) return null;
        String s = n.asText().strip();
        return s.length() > max ? s.substring(0, max) : s;
    }

    static List<String> list(JsonNode n, int maxItems, int maxChars) {
        List<String> out = new ArrayList<>();
        if (n != null && n.isArray()) {
            for (JsonNode item : n) {
                String s = text(item, maxChars);
                if (s != null) out.add(s);
                if (out.size() == maxItems) break;
            }
        }
        return out;
    }

    /** Wraps untrusted text so the model treats it as data. */
    static String fenced(String label, String text, int maxChars) {
        String t = text == null ? "" : text;
        if (t.length() > maxChars) t = t.substring(0, maxChars) + " …";
        return "<<<" + label + "\n" + t + "\n" + label + ">>>";
    }
}
