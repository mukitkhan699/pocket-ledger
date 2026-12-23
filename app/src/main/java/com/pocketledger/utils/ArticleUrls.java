package com.pocketledger.utils;

import java.net.URI;
import java.net.URISyntaxException;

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
