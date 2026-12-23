package com.zunari.pocketledger.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Unit tests for HTTP URL validation. Article URLs must be valid http(s) URLs
 * with a host before they are loaded in WebView or passed to the network
 * client.
 */
public class ArticleUrlsTest {

    @Test
    public void acceptsValidHttpsUrls() {
        assertTrue(ArticleUrls.isHttpUrl("https://example.com/article"));
        assertTrue(ArticleUrls.isHttpUrl("https://www.example.com/path?query=1"));
        assertTrue(ArticleUrls.isHttpUrl("http://example.com"));
    }

    @Test
    public void rejectsNullAndEmpty() {
        assertFalse(ArticleUrls.isHttpUrl(null));
        assertFalse(ArticleUrls.isHttpUrl(""));
        assertFalse(ArticleUrls.isHttpUrl("   "));
    }

    @Test
    public void rejectsNonHttpSchemes() {
        assertFalse(ArticleUrls.isHttpUrl("ftp://example.com/file"));
        assertFalse(ArticleUrls.isHttpUrl("file:///etc/passwd"));
        assertFalse(ArticleUrls.isHttpUrl("mailto:test@example.com"));
        assertFalse(ArticleUrls.isHttpUrl("tel:+1234567890"));
        assertFalse(ArticleUrls.isHttpUrl("javascript:alert(1)"));
    }

    @Test
    public void rejectsUrlsWithoutHost() {
        assertFalse(ArticleUrls.isHttpUrl("https://"));
        assertFalse(ArticleUrls.isHttpUrl("http://"));
        assertFalse(ArticleUrls.isHttpUrl("https:///path"));
    }

    @Test
    public void rejectsUrlsWithWhitespaceOrControlChars() {
        assertFalse(ArticleUrls.isHttpUrl("https://example.com/pa th"));
        assertFalse(ArticleUrls.isHttpUrl("https://example.com\tpath"));
    }

    @Test
    public void rejectsOpaqueUris() {
        assertFalse(ArticleUrls.isHttpUrl("mailto:test@example.com"));
    }
}
