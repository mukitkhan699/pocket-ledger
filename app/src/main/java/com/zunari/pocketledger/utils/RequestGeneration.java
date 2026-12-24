package com.zunari.pocketledger.utils;

/**
 * Tracks the generation of asynchronous loads so stale callbacks can be ignored.
 */
public final class RequestGeneration {

    private int current = 0;

    public int next() {
        return ++current;
    }

    public boolean isCurrent(int token) {
        return token != 0 && token == current;
    }

    public void invalidate() {
        current++;
    }
}
