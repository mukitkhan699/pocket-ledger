package com.pocketledger.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ArticleUrlsTest {

    @Test
    public void acceptsHttpAndHttpsUrls() {
        assertTrue(ArticleUrls.isHttpUrl("http://example.com/story"));
        assertTrue(ArticleUrls.isHttpUrl("https://example.com/story?utm=1#top"));
        assertTrue(ArticleUrls.isHttpUrl("HTTPS://EXAMPLE.COM/STORY"));
    }

    @Test
    public void rejectsMissingOrMalformedUrls() {
        assertFalse(ArticleUrls.isHttpUrl(null));
        assertFalse(ArticleUrls.isHttpUrl(""));
        assertFalse(ArticleUrls.isHttpUrl("   "));
        assertFalse(ArticleUrls.isHttpUrl("example.com/story"));
        assertFalse(ArticleUrls.isHttpUrl("/relative/story"));
        assertFalse(ArticleUrls.isHttpUrl("https://"));
        assertFalse(ArticleUrls.isHttpUrl("https:///path"));
        assertFalse(ArticleUrls.isHttpUrl("http://exa mple.com"));
        assertFalse(ArticleUrls.isHttpUrl("https://example.com/%zz"));
    }

    @Test
    public void rejectsNonHttpSchemesAndUserInfo() {
        assertFalse(ArticleUrls.isHttpUrl("ftp://example.com/story"));
        assertFalse(ArticleUrls.isHttpUrl("javascript:alert(1)"));
        assertFalse(ArticleUrls.isHttpUrl("mailto:user@example.com"));
        assertFalse(ArticleUrls.isHttpUrl("https://user:pass@example.com/story"));
    }
}
