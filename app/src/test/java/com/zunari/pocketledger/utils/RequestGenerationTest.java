package com.zunari.pocketledger.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RequestGenerationTest {

    @Test
    public void newerRequestInvalidatesOlderToken() {
        RequestGeneration generation = new RequestGeneration();
        int first = generation.next();
        assertTrue(generation.isCurrent(first));

        int second = generation.next();
        assertFalse(generation.isCurrent(first));
        assertTrue(generation.isCurrent(second));
    }

    @Test
    public void invalidateMakesEveryTokenStale() {
        RequestGeneration generation = new RequestGeneration();
        int token = generation.next();
        generation.invalidate();
        assertFalse(generation.isCurrent(token));
        assertFalse(generation.isCurrent(0));
    }
}
