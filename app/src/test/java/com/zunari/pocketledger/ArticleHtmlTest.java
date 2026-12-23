package com.zunari.pocketledger.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Unit tests for HTML-to-plain-text cleaning used by Explore article rows.
 * No Android framework required.
 */
public class ArticleHtmlTest {

    @Test
    public void returnsEmptyForNullOrEmpty() {
        assertEquals("", ArticleHtml.toPlainText(null));
        assertEquals("", ArticleHtml.toPlainText(""));
    }

    @Test
    public void stripsScriptAndStyleTags() {
        String html = "<script>alert('xss')</script><style>body{}</style><p>Hello</p>";
        assertEquals("Hello", ArticleHtml.toPlainText(html));
    }

    @Test
    public void decodesHtmlEntities() {
        assertEquals("Tom & Jerry", ArticleHtml.toPlainText("Tom &amp; Jerry"));
        assertEquals("He said \"hello\"", ArticleHtml.toPlainText("He said &quot;hello&quot;"));
    }

    @Test
    public void removesCdataMarkersButKeepsContent() {
        String result = ArticleHtml.toPlainText("<![CDATA[should remain]]><p>Real text</p>");
        assertTrue(result.contains("should remain"));
        assertTrue(result.contains("Real text"));
        assertFalse(result.contains("<![CDATA["));
        assertFalse(result.contains("]]>"));
    }

    @Test
    public void normalizesWhitespace() {
        assertEquals("one two three", ArticleHtml.toPlainText("one   two\tthree"));
    }

    @Test
    public void cleansTitle() {
        assertEquals("Clean Title", ArticleHtml.cleanTitle("<p>Clean  Title</p>"));
    }

    @Test
    public void handlesBlockBreaks() {
        String html = "<p>First paragraph</p><div>Second block</div>";
        String result = ArticleHtml.toPlainText(html);
        assertTrue(result.contains("First paragraph"));
        assertTrue(result.contains("Second block"));
    }
}
