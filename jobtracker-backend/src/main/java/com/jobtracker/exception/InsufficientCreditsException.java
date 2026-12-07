package com.jobtracker.exception;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Not enough AI credits left for an action. */
public class InsufficientCreditsException extends RuntimeException {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH);

    private final int needed;
    private final int available;

    public InsufficientCreditsException(int needed, int available, Instant refillsAt) {
        super("You need " + needed + (needed == 1 ? " credit" : " credits") + " for this and have "
                + available + " left." + (refillsAt == null ? ""
                : " Your monthly credits refill on " + DAY.format(refillsAt.atZone(ZoneOffset.UTC)) + "."));
        this.needed = needed;
        this.available = available;
    }

    public int getNeeded() { return needed; }

    public int getAvailable() { return available; }
}
