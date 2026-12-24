package com.zunari.pocketledger.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SubmissionGuardTest {

    @Test
    public void duplicateSubmissionsAreBlockedUntilReleased() {
        SubmissionGuard guard = new SubmissionGuard();
        assertFalse(guard.isInFlight());
        assertTrue(guard.begin());
        assertTrue(guard.isInFlight());
        assertFalse(guard.begin());

        guard.end();
        assertFalse(guard.isInFlight());
        assertTrue(guard.begin());
    }
}
