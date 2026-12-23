package com.zunari.pocketledger.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/**
 * Unit tests for RSS/Atom feed date parsing. No network or Android framework
 * required.
 */
public class FeedDateParserTest {

    @Test
    public void parsesIso8601WithMilliseconds() {
        assertEquals("2026-11-15T08:30:00.000Z",
                FeedDateParser.toIsoOrNull("2026-11-15T08:30:00.000Z"));
    }

    @Test
    public void parsesRfc1123Date() {
        assertEquals("2026-11-15T08:30:00.000Z",
                FeedDateParser.toIsoOrNull("Sun, 15 Nov 2026 08:30:00 GMT"));
    }

    @Test
    public void parsesRfc822WithNumericZone() {
        assertEquals("2026-11-15T08:30:00.000Z",
                FeedDateParser.toIsoOrNull("Sun, 15 Nov 2026 08:30:00 +0000"));
    }

    @Test
    public void parsesAtomDate() {
        assertEquals("2026-11-15T08:30:00.000Z",
                FeedDateParser.toIsoOrNull("2026-11-15T08:30:00Z"));
    }

    @Test
    public void parsesTwoDigitYearRssDate() {
        assertEquals("2026-11-15T08:30:00.000Z",
                FeedDateParser.toIsoOrNull("Sun, 15 Nov 26 08:30:00 GMT"));
    }

    @Test
    public void returnsNullForEmptyOrNull() {
        assertNull(FeedDateParser.toIsoOrNull(null));
        assertNull(FeedDateParser.toIsoOrNull(""));
        assertNull(FeedDateParser.toIsoOrNull("   "));
    }

    @Test
    public void returnsNullForUnparseable() {
        assertNull(FeedDateParser.toIsoOrNull("not-a-date"));
        assertNull(FeedDateParser.toIsoOrNull("random text"));
    }

    @Test
    public void nowIsoReturnsUtcIso() {
        String now = FeedDateParser.nowIso();
        assertEquals(24, now.length());
        assertEquals("Z", now.substring(now.length() - 1));
    }
}
