package com.pocketledger.network;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class FeedDateParser {

    private static final DateTimeFormatter OUTPUT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
                    .withZone(ZoneOffset.UTC);

    private static final Pattern TWO_DIGIT_YEAR = Pattern.compile(
            "^(\\p{L}{3},\\s+)?(\\d{1,2}\\s+\\p{L}{3}\\s+)(\\d{2})(\\s+.*)$");

    private static final DateTimeFormatter[] RFC_822_FORMATS = {
            DateTimeFormatter.RFC_1123_DATE_TIME,
            DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss XXX", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm Z", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("EEE, dd MMM yyyy, HH:mm:ss Z", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("EEE, dd MMM yyyy, HH:mm:ss", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm Z", Locale.ENGLISH)
    };

    private FeedDateParser() {
    }

    public static String toIsoOrNull(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String value = raw.trim().replaceAll("\\s+", " ");

        Instant instant = parseIso(value);
        if (instant == null) {
            instant = parseRfc822(value);
        }
        return instant == null ? null : OUTPUT.format(instant);
    }

    public static String nowIso() {
        return OUTPUT.format(Instant.now());
    }

    private static Instant parseIso(String value) {
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException ignored) {
            // try next format
        }
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException ignored) {
            // try next format
        }
        try {
            return ZonedDateTime.parse(value).toInstant();
        } catch (DateTimeParseException ignored) {
            // try next format
        }
        try {
            return LocalDateTime.parse(value).toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException ignored) {
            // try next format
        }
        try {
            return LocalDate.parse(value).atStartOfDay().toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private static Instant parseRfc822(String value) {
        value = expandTwoDigitYear(value);
        for (DateTimeFormatter format : RFC_822_FORMATS) {
            try {
                return ZonedDateTime.parse(value, format).toInstant();
            } catch (DateTimeParseException ignored) {
                // try without a zone
            }
            try {
                return LocalDateTime.parse(value, format).toInstant(ZoneOffset.UTC);
            } catch (DateTimeParseException ignored) {
                // try next format
            }
        }
        return null;
    }

    private static String expandTwoDigitYear(String value) {
        Matcher matcher = TWO_DIGIT_YEAR.matcher(value);
        if (!matcher.matches()) {
            return value;
        }
        int year = Integer.parseInt(matcher.group(3));
        return (matcher.group(1) == null ? "" : matcher.group(1))
                + matcher.group(2)
                + (2000 + year)
                + matcher.group(4);
    }
}
