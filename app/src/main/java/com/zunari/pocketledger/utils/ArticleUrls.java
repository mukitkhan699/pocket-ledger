package com.zunari.pocketledger.utils;

import java.net.URI;
import java.net.URISyntaxException;

/**
 * Validates that a string is an http(s) URL with a host. Used to gate article
 * URLs before they are loaded or passed to WebView, preventing arbitrary
 * schemes and opaque URIs.
 */
public final class ArticleUrls {

    private ArticleUrls() {
    }

    public static boolean isHttpUrl(String value) {
        if (value == null) {
            return false;
        }
        String candidate = value.trim();
        if (candidate.isEmpty()) {
            return false;
        }
        for (int i = 0; i < candidate.length(); i++) {
            char c = candidate.charAt(i);
            if (Character.isWhitespace(c) || Character.isISOControl(c)) {
                return false;
            }
        }
        try {
            URI uri = new URI(candidate);
            if (uri.isOpaque() || uri.getUserInfo() != null) {
                return false;
            }
            String scheme = uri.getScheme();
            if (scheme == null
                    || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
                return false;
            }
            String host = uri.getHost();
            return host != null && !host.trim().isEmpty();
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
