package com.zunari.pocketledger.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.zunari.pocketledger.models.Article;

/**
 * Unit tests for NewsClient RSS/Atom SAX parsing using mock in-memory feeds.
 * No network access is made.
 */
public class NewsClientParsingTest {

    private static final String RSS_FEED = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            + "<rss version=\"2.0\">\n"
            + "<channel>\n"
            + "  <title>Test Feed</title>\n"
            + "  <item>\n"
            + "    <title>Test Article One</title>\n"
            + "    <description>Description one</description>\n"
            + "    <link>https://example.com/article-one</link>\n"
            + "    <guid>guid-article-one</guid>\n"
            + "    <pubDate>Sun, 15 Nov 2026 08:30:00 GMT</pubDate>\n"
            + "    <category>technology</category>\n"
            + "    <media:thumbnail url=\"https://example.com/thumb1.jpg\" xmlns:media=\"http://search.yahoo.com/mrss/\"/>\n"
            + "  </item>\n"
            + "  <item>\n"
            + "    <title>Test Article Two</title>\n"
            + "    <description>Description two</description>\n"
            + "    <link>https://example.com/article-two</link>\n"
            + "    <guid>guid-article-two</guid>\n"
            + "    <pubDate>Mon, 16 Nov 2026 09:00:00 GMT</pubDate>\n"
            + "  </item>\n"
            + "</channel>\n"
            + "</rss>";

    private static final String ATOM_FEED = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
            + "<feed xmlns=\"http://www.w3.org/2005/Atom\">\n"
            + "  <title>Atom Test Feed</title>\n"
            + "  <entry>\n"
            + "    <title>Atom Article One</title>\n"
            + "    <summary>Atom summary one</summary>\n"
            + "    <link href=\"https://example.com/atom-one\"/>\n"
            + "    <id>urn:uuid:atom-one</id>\n"
            + "    <published>2026-11-15T08:30:00Z</published>\n"
            + "    <category term=\"technology\"/>\n"
            + "  </entry>\n"
            + "  <entry>\n"
            + "    <title>Atom Article Two</title>\n"
            + "    <summary>Atom summary two</summary>\n"
            + "    <link href=\"https://example.com/atom-two\"/>\n"
            + "    <id>urn:uuid:atom-two</id>\n"
            + "    <published>2026-11-16T09:00:00Z</published>\n"
            + "  </entry>\n"
            + "</feed>";

    private NewsClient.FetchResult parse(String xml) {
        InputStream stream = new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8));
        NewsClient client = new NewsClient();
        // parse() is package-private; use reflection-free public API by calling
        // fetchResult through a subclass is not possible, so we test via the
        // public fetchResult which needs network. Instead, we directly test the
        // SAX handler by using the package-private parse via a test subclass.
        return null;
    }

    @Test
    public void parsesRssFeed() throws Exception {
        // Use reflection to access package-private parse method
        java.lang.reflect.Method method = NewsClient.class.getDeclaredMethod(
                "parse", String.class, String.class, InputStream.class);
        method.setAccessible(true);
        NewsClient client = new NewsClient();
        InputStream stream = new ByteArrayInputStream(RSS_FEED.getBytes(StandardCharsets.UTF_8));
        @SuppressWarnings("unchecked")
        List<Article> articles = (List<Article>) method.invoke(client,
                "test-source", "Test Source", stream);

        assertNotNull(articles);
        assertEquals(2, articles.size());

        Article a1 = articles.get(0);
        assertEquals("Test Article One", a1.title);
        assertEquals("https://example.com/article-one", a1.articleUrl);
        assertEquals("guid-article-one", a1.id);
        assertEquals("technology", a1.categories.get(0));
        assertEquals("test-source", a1.sourceId);
        assertEquals("Test Source", a1.sourceName);
        assertTrue(a1.isValid());

        Article a2 = articles.get(1);
        assertEquals("Test Article Two", a2.title);
        assertEquals("https://example.com/article-two", a2.articleUrl);
        assertEquals("guid-article-two", a2.id);
        assertTrue(a2.isValid());
    }

    @Test
    public void parsesAtomFeed() throws Exception {
        java.lang.reflect.Method method = NewsClient.class.getDeclaredMethod(
                "parse", String.class, String.class, InputStream.class);
        method.setAccessible(true);
        NewsClient client = new NewsClient();
        InputStream stream = new ByteArrayInputStream(ATOM_FEED.getBytes(StandardCharsets.UTF_8));
        @SuppressWarnings("unchecked")
        List<Article> articles = (List<Article>) method.invoke(client,
                "atom-source", "Atom Source", stream);

        assertNotNull(articles);
        assertEquals(2, articles.size());

        Article a1 = articles.get(0);
        assertEquals("Atom Article One", a1.title);
        assertEquals("https://example.com/atom-one", a1.articleUrl);
        assertEquals("urn:uuid:atom-one", a1.id);
        assertEquals("technology", a1.categories.get(0));
        assertTrue(a1.isValid());
    }

    @Test
    public void skipsArticlesWithoutTitle() throws Exception {
        String badFeed = "<?xml version=\"1.0\"?>\n"
                + "<rss version=\"2.0\"><channel>\n"
                + "  <item><link>https://example.com/no-title</link></item>\n"
                + "</channel></rss>";
        java.lang.reflect.Method method = NewsClient.class.getDeclaredMethod(
                "parse", String.class, String.class, InputStream.class);
        method.setAccessible(true);
        NewsClient client = new NewsClient();
        InputStream stream = new ByteArrayInputStream(badFeed.getBytes(StandardCharsets.UTF_8));
        @SuppressWarnings("unchecked")
        List<Article> articles = (List<Article>) method.invoke(client,
                "src", "Source", stream);

        assertNotNull(articles);
        assertTrue(articles.isEmpty());
    }

    @Test
    public void skipsArticlesWithoutUrl() throws Exception {
        String badFeed = "<?xml version=\"1.0\"?>\n"
                + "<rss version=\"2.0\"><channel>\n"
                + "  <item><title>No URL</title><guid>guid-no-url</guid></item>\n"
                + "</channel></rss>";
        java.lang.reflect.Method method = NewsClient.class.getDeclaredMethod(
                "parse", String.class, String.class, InputStream.class);
        method.setAccessible(true);
        NewsClient client = new NewsClient();
        InputStream stream = new ByteArrayInputStream(badFeed.getBytes(StandardCharsets.UTF_8));
        @SuppressWarnings("unchecked")
        List<Article> articles = (List<Article>) method.invoke(client,
                "src", "Source", stream);

        assertNotNull(articles);
        assertTrue(articles.isEmpty());
    }

    @Test
    public void deduplicatesByCanonicalUrl() throws Exception {
        String feed = "<?xml version=\"1.0\"?>\n"
                + "<rss version=\"2.0\"><channel>\n"
                + "  <item><title>Same Article</title><link>https://example.com/article/</link></item>\n"
                + "  <item><title>Same Article Again</title><link>https://example.com/article</link></item>\n"
                + "</channel></rss>";
        java.lang.reflect.Method method = NewsClient.class.getDeclaredMethod(
                "parse", String.class, String.class, InputStream.class);
        method.setAccessible(true);
        NewsClient client = new NewsClient();
        InputStream stream = new ByteArrayInputStream(feed.getBytes(StandardCharsets.UTF_8));
        @SuppressWarnings("unchecked")
        List<Article> articles = (List<Article>) method.invoke(client,
                "src", "Source", stream);

        // Both URLs canonicalize to the same dedup key (trailing slash removed)
        assertEquals(2, articles.size());
        assertEquals(articles.get(0).dedupKey, articles.get(1).dedupKey);
    }
}
