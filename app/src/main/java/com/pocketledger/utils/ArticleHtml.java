package com.pocketledger.utils;

import java.util.Locale;
import java.util.regex.Pattern;

public final class ArticleHtml {

    private static final Pattern ENCODED_TAG = Pattern.compile(
            "&lt;\\s*/?\\s*(?:a|abbr|article|aside|b|blockquote|br|code|dd|del|div|dl|dt|em|figcaption|figure|footer|h[1-6]|header|hr|i|img|ins|li|ol|p|pre|q|s|section|small|span|strong|sub|sup|table|tbody|td|tfoot|th|thead|tr|u|ul)\\b",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern COMMENT = Pattern.compile("<!--.*?(?:-->|$)", Pattern.DOTALL);

    private static final Pattern SCRIPT_STYLE = Pattern.compile(
            "(?is)<\\s*(script|style)\\b[^>]*>.*?(?:<\\s*/\\s*\\1\\s*>|$)");

    private static final Pattern WHITESPACE = Pattern.compile("[\\t\\x0B\\f]+");
    private static final Pattern SPACES = Pattern.compile(" +");
    private static final Pattern SPACES_AROUND_NEWLINE = Pattern.compile(" *\\n *");
    private static final Pattern MANY_NEWLINES = Pattern.compile("\\n{3,}");
    private static final Pattern UNICODE_SPACES =
            Pattern.compile("[\\u2000-\\u200A\\u202F\\u205F\\u3000]");

    private ArticleHtml() {
    }

    public static String toPlainText(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }

        String input = value.replace("\r\n", "\n").replace('\r', '\n');
        if (ENCODED_TAG.matcher(input).find()) {
            input = decodeEntities(input);
        }

        input = input.replace("<![CDATA[", "").replace("]]>", "");
        input = COMMENT.matcher(input).replaceAll("");
        input = SCRIPT_STYLE.matcher(input).replaceAll(" ");

        return normalizeWhitespace(scan(input));
    }

    public static String cleanTitle(String value) {
        String text = toPlainText(value);
        if (text.isEmpty()) {
            return "";
        }
        text = text.replace('\n', ' ');
        return SPACES.matcher(text).replaceAll(" ").trim();
    }

    private static String scan(String input) {
        StringBuilder output = new StringBuilder(input.length());
        int index = 0;
        int length = input.length();

        while (index < length) {
            if (input.charAt(index) == '<' && isTagStart(input, index)) {
                int end = findTagEnd(input, index + 1);
                if (end < 0) {
                    break;
                }
                appendBlockBreak(input.substring(index + 1, end), output);
                index = end + 1;
                continue;
            }

            int next = nextTagStart(input, index);
            String text = input.substring(index, next);
            output.append(decodeEntities(text));
            index = next;
        }

        return output.toString();
    }

    private static boolean isTagStart(String input, int index) {
        int next = index + 1;
        if (next >= input.length()) {
            return false;
        }
        char c = input.charAt(next);
        return Character.isLetter(c) || c == '/' || c == '!' || c == '?';
    }

    private static int nextTagStart(String input, int from) {
        int index = input.indexOf('<', from);
        while (index >= 0) {
            if (isTagStart(input, index)) {
                return index;
            }
            index = input.indexOf('<', index + 1);
        }
        return input.length();
    }

    private static int findTagEnd(String input, int from) {
        char quote = 0;
        for (int i = from; i < input.length(); i++) {
            char c = input.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                }
            } else if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '>') {
                return i;
            }
        }
        return -1;
    }

    private static void appendBlockBreak(String rawTag, StringBuilder output) {
        String tag = rawTag.trim();
        if (tag.isEmpty() || tag.startsWith("!") || tag.startsWith("?")) {
            return;
        }
        if (tag.startsWith("/")) {
            tag = tag.substring(1).trim();
        }
        if (tag.endsWith("/")) {
            tag = tag.substring(0, tag.length() - 1).trim();
        }

        int end = 0;
        while (end < tag.length()) {
            char c = tag.charAt(end);
            if (Character.isLetterOrDigit(c) || c == '-' || c == ':') {
                end++;
            } else {
                break;
            }
        }
        if (end == 0) {
            return;
        }

        String name = tag.substring(0, end).toLowerCase(Locale.ROOT);
        int colon = name.lastIndexOf(':');
        if (colon >= 0) {
            name = name.substring(colon + 1);
        }

        if ("br".equals(name) || isBlockElement(name)) {
            output.append('\n');
        }
    }

    private static boolean isBlockElement(String name) {
        switch (name) {
            case "address":
            case "article":
            case "aside":
            case "blockquote":
            case "dd":
            case "div":
            case "dl":
            case "dt":
            case "figcaption":
            case "figure":
            case "footer":
            case "h1":
            case "h2":
            case "h3":
            case "h4":
            case "h5":
            case "h6":
            case "header":
            case "hr":
            case "li":
            case "ol":
            case "p":
            case "pre":
            case "section":
            case "table":
            case "tbody":
            case "td":
            case "tfoot":
            case "th":
            case "thead":
            case "tr":
            case "ul":
                return true;
            default:
                return false;
        }
    }

    private static String decodeEntities(String text) {
        if (text.indexOf('&') < 0) {
            return text;
        }

        StringBuilder output = new StringBuilder(text.length());
        int index = 0;
        while (index < text.length()) {
            char c = text.charAt(index);
            if (c == '&') {
                int semi = text.indexOf(';', index + 1);
                if (semi > index + 1 && semi - index <= 32) {
                    String decoded = decodeEntity(text.substring(index + 1, semi));
                    if (decoded != null) {
                        output.append(decoded);
                        index = semi + 1;
                        continue;
                    }
                }
            }
            output.append(c);
            index++;
        }
        return output.toString();
    }

    private static String decodeEntity(String entity) {
        if (entity.isEmpty()) {
            return null;
        }
        if (entity.charAt(0) == '#') {
            return decodeNumericEntity(entity);
        }
        String decoded = decodeNamedEntity(entity);
        if (decoded != null) {
            return decoded;
        }
        return decodeNamedEntity(entity.toLowerCase(Locale.ROOT));
    }

    private static String decodeNumericEntity(String entity) {
        try {
            int codePoint;
            if (entity.length() > 1
                    && (entity.charAt(1) == 'x' || entity.charAt(1) == 'X')) {
                codePoint = Integer.parseInt(entity.substring(2), 16);
            } else {
                codePoint = Integer.parseInt(entity.substring(1), 10);
            }
            if (!Character.isValidCodePoint(codePoint)
                    || codePoint == 0
                    || (codePoint >= 0xD800 && codePoint <= 0xDFFF)) {
                return null;
            }
            return new StringBuilder().appendCodePoint(codePoint).toString();
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String decodeNamedEntity(String name) {
        switch (name) {
            case "amp":
                return "&";
            case "lt":
                return "<";
            case "gt":
                return ">";
            case "quot":
                return "\"";
            case "apos":
                return "'";
            case "nbsp":
                return "\u00A0";
            case "ensp":
                return "\u2002";
            case "emsp":
                return "\u2003";
            case "thinsp":
                return "\u2009";
            case "zwnj":
                return "\u200C";
            case "zwj":
                return "\u200D";
            case "lrm":
                return "\u200E";
            case "rlm":
                return "\u200F";
            case "ndash":
                return "\u2013";
            case "mdash":
                return "\u2014";
            case "hellip":
                return "\u2026";
            case "lsquo":
                return "\u2018";
            case "rsquo":
                return "\u2019";
            case "sbquo":
                return "\u201A";
            case "ldquo":
                return "\u201C";
            case "rdquo":
                return "\u201D";
            case "bdquo":
                return "\u201E";
            case "laquo":
                return "\u00AB";
            case "raquo":
                return "\u00BB";
            case "lsaquo":
                return "\u2039";
            case "rsaquo":
                return "\u203A";
            case "bull":
                return "\u2022";
            case "middot":
                return "\u00B7";
            case "copy":
                return "\u00A9";
            case "reg":
                return "\u00AE";
            case "trade":
                return "\u2122";
            case "euro":
                return "\u20AC";
            case "pound":
                return "\u00A3";
            case "yen":
                return "\u00A5";
            case "cent":
                return "\u00A2";
            case "deg":
                return "\u00B0";
            case "plusmn":
                return "\u00B1";
            case "frac12":
                return "\u00BD";
            case "frac14":
                return "\u00BC";
            case "frac34":
                return "\u00BE";
            case "times":
                return "\u00D7";
            case "divide":
                return "\u00F7";
            case "micro":
                return "\u00B5";
            case "para":
                return "\u00B6";
            case "sect":
                return "\u00A7";
            case "dagger":
                return "\u2020";
            case "Dagger":
                return "\u2021";
            case "prime":
                return "\u2032";
            case "Prime":
                return "\u2033";
            case "infin":
                return "\u221E";
            case "ne":
                return "\u2260";
            case "le":
                return "\u2264";
            case "ge":
                return "\u2265";
            case "larr":
                return "\u2190";
            case "rarr":
                return "\u2192";
            case "uarr":
                return "\u2191";
            case "darr":
                return "\u2193";
            case "harr":
                return "\u2194";
            case "hearts":
                return "\u2665";
            case "spades":
                return "\u2660";
            case "clubs":
                return "\u2663";
            case "diams":
                return "\u2666";
            case "check":
                return "\u2713";
            case "eacute":
                return "\u00E9";
            case "egrave":
                return "\u00E8";
            case "ecirc":
                return "\u00EA";
            case "euml":
                return "\u00EB";
            case "agrave":
                return "\u00E0";
            case "aacute":
                return "\u00E1";
            case "acirc":
                return "\u00E2";
            case "atilde":
                return "\u00E3";
            case "auml":
                return "\u00E4";
            case "aring":
                return "\u00E5";
            case "aelig":
                return "\u00E6";
            case "ccedil":
                return "\u00E7";
            case "iacute":
                return "\u00ED";
            case "igrave":
                return "\u00EC";
            case "icirc":
                return "\u00EE";
            case "iuml":
                return "\u00EF";
            case "ntilde":
                return "\u00F1";
            case "oacute":
                return "\u00F3";
            case "ograve":
                return "\u00F2";
            case "ocirc":
                return "\u00F4";
            case "otilde":
                return "\u00F5";
            case "ouml":
                return "\u00F6";
            case "oslash":
                return "\u00F8";
            case "uacute":
                return "\u00FA";
            case "ugrave":
                return "\u00F9";
            case "ucirc":
                return "\u00FB";
            case "uuml":
                return "\u00FC";
            case "yacute":
                return "\u00FD";
            case "yuml":
                return "\u00FF";
            case "szlig":
                return "\u00DF";
            default:
                return null;
        }
    }

    private static String normalizeWhitespace(String text) {
        String normalized = text
                .replace('\u00A0', ' ')
                .replace('\u200B', '\0')
                .replace('\u200C', '\0')
                .replace('\u200D', '\0')
                .replace('\uFEFF', '\0');
        normalized = normalized.replace("\0", "");
        normalized = UNICODE_SPACES.matcher(normalized).replaceAll(" ");
        normalized = WHITESPACE.matcher(normalized).replaceAll(" ");
        normalized = SPACES_AROUND_NEWLINE.matcher(normalized).replaceAll("\n");
        normalized = SPACES.matcher(normalized).replaceAll(" ");
        normalized = MANY_NEWLINES.matcher(normalized).replaceAll("\n\n");
        return normalized.trim();
    }
}
