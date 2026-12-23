package com.pocketledger.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.pocketledger.models.Article;
import com.pocketledger.utils.ArticleHtml;

import org.junit.Test;
import org.xml.sax.SAXException;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class NewsClientParsingTest {

    private final NewsClient client = new NewsClient();

    @Test
    public void parsesRss2WithOptionalMediaAndCategories() throws Exception {
        List<Article> articles = parseFixture("rss2.xml");

        assertEquals(2, articles.size());

        Article first = articles.get(0);
        assertEquals("First story", first.title);
        assertEquals("First description", first.description);
        assertEquals("https://example.com/first", first.articleUrl);
        assertEquals("story-1", first.id);
        assertEquals("2026-11-16T13:40:27.000Z", first.publishedAt);
        assertEquals("https://example.com/first.jpg", first.thumbnailUrl);
        assertEquals("en", first.language);
        assertTrue(first.categories.contains("Business"));

        Article second = articles.get(1);
        assertEquals("Market rallies today", second.title);
        assertEquals("2026-11-16T04:27:46.000Z", second.publishedAt);
        assertEquals("https://example.com/second.jpg", second.thumbnailUrl);
    }

    @Test
    public void parsesRss1RdfWithDcDateAndLanguage() throws Exception {
        List<Article> articles = parseFixture("rdf.xml");

        assertEquals(1, articles.size());
        Article article = articles.get(0);
        assertEquals("RDF story", article.title);
        assertEquals("https://example.org/rdf-story", article.articleUrl);
        assertEquals("2026-11-16T14:42:56.000Z", article.publishedAt);
        assertEquals("en", article.language);
        assertTrue(article.categories.contains("World"));
    }

    @Test
    public void parsesAtomLinksAndDatesWithoutIds() throws Exception {
        List<Article> articles = parseFixture("atom.xml");

        assertEquals(2, articles.size());

        Article first = articles.get(0);
        assertEquals("Atom story", first.title);
        assertEquals("https://example.net/story", first.articleUrl);
        assertEquals("tag:example.net,2026:story", first.id);
        assertEquals("2026-11-16T14:45:56.000Z", first.publishedAt);
        assertEquals("Atom summary", first.description);
        assertEquals("en", first.language);
        assertTrue(first.categories.contains("Tech"));

        Article second = articles.get(1);
        assertEquals("Link only story", second.title);
        assertEquals("https://example.net/link-only", second.articleUrl);
        assertEquals("2026-11-15T10:00:00.000Z", second.publishedAt);
    }

    @Test
    public void keepsArticleWhenDescriptionImageAndDateAreMissing() throws Exception {
        List<Article> articles = parseFixture("missing_optional.xml");

        assertEquals(1, articles.size());
        Article article = articles.get(0);
        assertEquals("Bare story", article.title);
        assertEquals("https://example.com/bare", article.articleUrl);
        assertNull(article.description);
        assertNull(article.thumbnailUrl);
        assertNotNull(article.publishedAt);
        assertTrue(article.publishedAt.endsWith("Z"));
        assertTrue(article.categories.isEmpty());
    }

    @Test
    public void cleansEscapedHtmlInDescriptions() throws Exception {
        List<Article> articles = parseFixture("escaped_html.xml");

        assertEquals(1, articles.size());
        Article article = articles.get(0);
        assertEquals("Escaped HTML & story", article.title);
        assertEquals("<p>Escaped &lt;b&gt;markup&lt;/b&gt; &amp; more</p>",
                article.description);
        assertEquals("Escaped markup & more", ArticleHtml.toPlainText(article.description));
        assertEquals("Escaped HTML & story", ArticleHtml.cleanTitle(article.title));
    }

    @Test
    public void cleansCdataHtmlInTitlesAndDescriptions() throws Exception {
        List<Article> articles = parseFixture("cdata_html.xml");

        assertEquals(1, articles.size());
        Article article = articles.get(0);
        assertEquals("<b>CDATA</b> story", article.title);
        assertEquals("CDATA story", ArticleHtml.cleanTitle(article.title));
        assertEquals("<p>CDATA <strong>story</strong></p><p>Second &amp; final</p>",
                article.description);
        assertEquals("CDATA story\n\nSecond & final",
                ArticleHtml.toPlainText(article.description));
    }

    @Test
    public void ignoresNestedInlineLinksWhenParsingAtomContent() throws Exception {
        List<Article> articles = parseFixture("nested_inline_atom.xml");

        assertEquals(1, articles.size());
        Article article = articles.get(0);
        assertEquals("Atom nested", article.title);
        assertEquals("https://example.com/atom-article", article.articleUrl);
        assertEquals("Atom inline link content", article.description);
    }

    @Test
    public void skipsItemsWithInvalidOrNonHttpArticleUrls() throws Exception {
        List<Article> articles = parseFixture("url_validation.xml");

        assertEquals(2, articles.size());
        assertEquals("Valid http link", articles.get(0).title);
        assertEquals("http://example.com/http-story", articles.get(0).articleUrl);
        assertEquals("Valid guid fallback", articles.get(1).title);
        assertEquals("https://example.com/guid-story", articles.get(1).articleUrl);
    }

    @Test
    public void parsesInlineXmlInput() throws Exception {
        String xml = "<?xml version=\"1.0\"?><rss version=\"2.0\"><channel>"
                + "<title>Inline</title><item><title>Inline story</title>"
                + "<link>javascript:alert(1)</link>"
                + "<guid isPermaLink=\"true\">https://example.com/inline</guid>"
                + "</item></channel></rss>";

        List<Article> articles = parseXml(xml);

        assertEquals(1, articles.size());
        assertEquals("https://example.com/inline", articles.get(0).articleUrl);
    }

    @Test
    public void rejectsMalformedXml() {
        assertThrows(SAXException.class, () -> parseFixture("malformed.xml"));
    }

    @Test
    public void rejectsNonHttpFeedUrlWithoutNetworkRequest() {
        NewsClient.FetchResult result = client.fetchResult(
                "source", "Source", "ftp://example.com/feed.xml");

        assertFalse(result.success);
        assertFalse(result.hasArticles());
        assertEquals("Invalid feed URL", result.error);
    }

    private List<Article> parseXml(String xml) throws Exception {
        try (InputStream stream = new ByteArrayInputStream(
                xml.getBytes(StandardCharsets.UTF_8))) {
            return client.parse("test-source", "Test Source", stream);
        }
    }

    private List<Article> parseFixture(String name) throws Exception {
        try (InputStream stream = getClass().getResourceAsStream("/fixtures/" + name)) {
            assertNotNull("Missing fixture " + name, stream);
            return client.parse("test-source", "Test Source", stream);
        }
    }
}
