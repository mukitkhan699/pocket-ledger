package com.zunari.pocketledger.utils;

/**
 * Prevents duplicate submissions while an asynchronous action is in flight.
 */
public final class SubmissionGuard {

    private boolean inFlight;

    public boolean begin() {
        if (inFlight) {
            return false;
        }
        inFlight = true;
        return true;
    }

    public void end() {
        inFlight = false;
    }

    public boolean isInFlight() {
        return inFlight;
    }
}
