package com.pocketledger.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class FeedDateParserTest {

    @Test
    public void parsesRfc1123Gmt() {
        assertEquals("2026-11-16T13:40:27.000Z",
                FeedDateParser.toIsoOrNull("Mon, 16 Nov 2026 13:40:27 GMT"));
    }

    @Test
    public void parsesRfc822WithNumericOffset() {
        assertEquals("2026-11-16T04:27:46.000Z",
                FeedDateParser.toIsoOrNull("Mon, 16 Nov 2026 09:27:46 +0500"));
    }

    @Test
    public void parsesTwoDigitYear() {
        assertEquals("2026-11-16T04:27:46.000Z",
                FeedDateParser.toIsoOrNull("Mon, 16 Nov 26 09:27:46 +0500"));
    }

    @Test
    public void parsesRfc1123WithoutZoneAsUtc() {
        assertEquals("2026-11-16T20:38:55.000Z",
                FeedDateParser.toIsoOrNull("Mon, 16 Nov 2026, 20:38:55"));
    }

    @Test
    public void parsesIsoWithOffset() {
        assertEquals("2026-11-16T14:42:56.000Z",
                FeedDateParser.toIsoOrNull("2026-11-16T23:42:56+09:00"));
    }

    @Test
    public void parsesDateOnly() {
        assertEquals("2026-11-16T00:00:00.000Z",
                FeedDateParser.toIsoOrNull("2026-11-16"));
    }

    @Test
    public void rejectsBlankAndInvalidDates() {
        assertNull(FeedDateParser.toIsoOrNull(null));
        assertNull(FeedDateParser.toIsoOrNull(""));
        assertNull(FeedDateParser.toIsoOrNull("not a date"));
    }
}
