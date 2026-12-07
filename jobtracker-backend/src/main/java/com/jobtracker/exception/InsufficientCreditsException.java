package com.jobtracker.exception;

/** Not enough AI credits left for an action. */
public class InsufficientCreditsException extends RuntimeException {
    private final int needed;
    private final int available;

    public InsufficientCreditsException(int needed, int available) {
        super("You need " + needed + (needed == 1 ? " credit" : " credits") + " for this, and have "
                + available + " left. Your credits refill each month, or upgrade for more.");
        this.needed = needed;
        this.available = available;
    }

    public int getNeeded() { return needed; }

    public int getAvailable() { return available; }
}
