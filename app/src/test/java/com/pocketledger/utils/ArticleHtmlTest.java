package com.pocketledger.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ArticleHtmlTest {

    @Test
    public void convertsNestedInlineHtmlToPlainText() {
        String html = "<p>Hello <em>very <strong>important</strong></em> news</p>";

        assertEquals("Hello very important news", ArticleHtml.toPlainText(html));
    }

    @Test
    public void keepsParagraphSeparation() {
        String html = "<p>One</p><p>Two</p><p>Three</p>";

        assertEquals("One\n\nTwo\n\nThree", ArticleHtml.toPlainText(html));
    }

    @Test
    public void decodesNamedAndNumericEntities() {
        String text = "Tom &amp; Jerry &lt;3 &#39;ok&#39; &nbsp;end";

        assertEquals("Tom & Jerry <3 'ok' end", ArticleHtml.toPlainText(text));
    }

    @Test
    public void preservesNamedEntityCase() {
        assertEquals("\u2020 \u2021", ArticleHtml.toPlainText("&dagger; &Dagger;"));
    }

    @Test
    public void handlesMalformedHtml() {
        assertEquals("Broken bold text", ArticleHtml.toPlainText("Broken <b>bold <i>text"));
    }

    @Test
    public void handlesDoubleEncodedMarkup() {
        String html = "&lt;p&gt;Double &amp;amp; encoded&lt;/p&gt;";

        assertEquals("Double & encoded", ArticleHtml.toPlainText(html));
    }

    @Test
    public void doesNotRepeatedlyDecodeEntities() {
        String text = "&amp;lt;b&amp;gt;not a tag&amp;lt;/b&amp;gt;";

        assertEquals("&lt;b&gt;not a tag&lt;/b&gt;", ArticleHtml.toPlainText(text));
    }

    @Test
    public void handlesEmptyValues() {
        assertEquals("", ArticleHtml.toPlainText(null));
        assertEquals("", ArticleHtml.toPlainText(""));
        assertEquals("", ArticleHtml.toPlainText("   "));
        assertEquals("", ArticleHtml.cleanTitle(null));
    }

    @Test
    public void preservesLessThanInPlainText() {
        assertEquals("2 < 3 and 4 > 1", ArticleHtml.toPlainText("2 < 3 and 4 > 1"));
    }

    @Test
    public void stripsScriptAndStyleContent() {
        String html = "<p>Hello</p><script>alert(1)</script>"
                + "<style>.x{}</style><p>World</p>";

        assertEquals("Hello\n\nWorld", ArticleHtml.toPlainText(html));
    }

    @Test
    public void handlesCdataWrappers() {
        assertEquals("Hello", ArticleHtml.toPlainText("<![CDATA[<p>Hello</p>]]>"));
    }

    @Test
    public void cleanTitleCollapsesWhitespaceAndMarkup() {
        assertEquals("Breaking News", ArticleHtml.cleanTitle("<b>Breaking</b>\n  News"));
    }
}
