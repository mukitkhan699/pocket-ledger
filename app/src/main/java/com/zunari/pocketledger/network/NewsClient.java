package com.zunari.pocketledger.network;

import com.zunari.pocketledger.models.Article;
import com.zunari.pocketledger.utils.ArticleUrls;
import com.zunari.pocketledger.utils.FeedDateParser;

import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Fetches and parses RSS/Atom feeds from publishers. Uses OkHttp directly
 * (no third-party news SDK, no Supabase). All parsing is local SAX-based XML
 * parsing; no remote code execution.
 *
 * Feed URLs are public publisher RSS/Atom endpoints. No authentication is
 * required. A 2 MB response cap and timeouts protect against abusive feeds.
 */
public class NewsClient {

    private static final int CONNECT_TIMEOUT_SECONDS = 15;
    private static final int READ_TIMEOUT_SECONDS = 30;
    private static final int MAX_RESPONSE_BYTES = 2 * 1024 * 1024; // 2 MB cap

    private final OkHttpClient client;

    public NewsClient() {
        client = new OkHttpClient.Builder()
                .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .followRedirects(true)
                .followSslRedirects(true)
                .build();
    }

    public List<Article> fetch(String sourceId, String sourceName, String feedUrl) {
        return fetchResult(sourceId, sourceName, feedUrl).articles;
    }

    public FetchResult fetchResult(String sourceId, String sourceName, String feedUrl) {
        if (!ArticleUrls.isHttpUrl(feedUrl)) {
            return FetchResult.failure(0, 0, "Invalid feed URL");
        }

        Response response = null;
        try {
            Request request;
            try {
                request = new Request.Builder()
                        .url(feedUrl.trim())
                        .header("User-Agent", "PocketLedger/1.0")
                        .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
                        .build();
            } catch (IllegalArgumentException e) {
                return FetchResult.failure(0, 0, "Invalid feed URL");
            }
            response = client.newCall(request).execute();
            int status = response.code();
            if (!response.isSuccessful()) {
                return FetchResult.failure(status, 0, "HTTP " + status);
            }
            ResponseBody body = response.body();
            if (body == null) {
                return FetchResult.failure(status, 0, "Empty response body");
            }
            byte[] payload = readBody(body.byteStream());
            if (payload.length == 0) {
                return FetchResult.failure(status, 0, "Empty response body");
            }
            List<Article> articles = parse(
                    sourceId, sourceName, new ByteArrayInputStream(payload));
            return new FetchResult(articles, status, payload.length, true, null);
        } catch (IOException | SAXException | ParserConfigurationException e) {
            return FetchResult.failure(response != null ? response.code() : 0, 0, describe(e));
        } finally {
            if (response != null) {
                response.close();
            }
        }
    }

    List<Article> parse(String sourceId, String sourceName, InputStream stream)
            throws IOException, SAXException, ParserConfigurationException {
        SAXParserFactory factory = SAXParserFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setValidating(false);
        setFeatureQuietly(factory, "http://xml.org/sax/features/external-general-entities", false);
        setFeatureQuietly(factory, "http://xml.org/sax/features/external-parameter-entities", false);
        setFeatureQuietly(factory, "http://apache.org/xml/features/nonvalidating/load-external-dtd", false);

        SAXParser parser = factory.newSAXParser();
        FeedHandler handler = new FeedHandler(sourceId, sourceName);
        parser.parse(new InputSource(stream), handler);
        return handler.articles;
    }

    private static void setFeatureQuietly(SAXParserFactory factory, String feature, boolean value) {
        try {
            factory.setFeature(feature, value);
        } catch (Exception ignored) {
            // Not every Android SAX implementation supports every optional feature.
        }
    }

    private static byte[] readBody(InputStream stream) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        int total = 0;
        try {
            while ((read = stream.read(buffer)) != -1) {
                total += read;
                if (total > MAX_RESPONSE_BYTES) {
                    throw new IOException("Response exceeded 2 MB");
                }
                output.write(buffer, 0, read);
            }
        } finally {
            stream.close();
        }
        return output.toByteArray();
    }

    private static String describe(Exception e) {
        String message = e.getMessage();
        String result = e.getClass().getSimpleName()
                + (message == null || message.isEmpty() ? "" : ": " + message);
        return result.length() > 200 ? result.substring(0, 200) : result;
    }

    public static final class FetchResult {
        public final List<Article> articles;
        public final int httpStatus;
        public final int responseBytes;
        public final boolean success;
        public final String error;

        FetchResult(List<Article> articles, int httpStatus, int responseBytes,
                    boolean success, String error) {
            this.articles = articles != null ? articles : new ArrayList<>();
            this.httpStatus = httpStatus;
            this.responseBytes = responseBytes;
            this.success = success;
            this.error = error;
        }

        static FetchResult failure(int httpStatus, int responseBytes, String error) {
            return new FetchResult(new ArrayList<>(), httpStatus, responseBytes, false, error);
        }

        public boolean hasArticles() {
            return !articles.isEmpty();
        }
    }

    private final class FeedHandler extends DefaultHandler {

        private final String sourceId;
        private final String sourceName;
        private final List<Article> articles = new ArrayList<>();
        private final StringBuilder text = new StringBuilder();
        private final ItemState item = new ItemState();

        private String feedLanguage;
        private String currentField;
        private int currentFieldDepth;
        private boolean inItem;
        private boolean inChannel;
        private boolean inFeed;

        FeedHandler(String sourceId, String sourceName) {
            this.sourceId = sourceId;
            this.sourceName = sourceName;
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attributes) {
            String name = elementName(localName, qName);
            if (name.isEmpty()) {
                return;
            }

            if ("item".equals(name) || "entry".equals(name)) {
                inItem = true;
                item.reset();
                currentField = null;
                currentFieldDepth = 0;
                text.setLength(0);
                return;
            }
            if ("channel".equals(name)) {
                inChannel = true;
                currentField = null;
                currentFieldDepth = 0;
                return;
            }
            if ("feed".equals(name)) {
                inFeed = true;
                currentField = null;
                currentFieldDepth = 0;
                String lang = attributes.getValue("http://www.w3.org/XML/1998/namespace", "lang");
                if (isBlank(feedLanguage) && !isBlank(lang)) {
                    feedLanguage = lang.trim();
                }
                return;
            }

            boolean capturing = currentField != null;
            if (capturing) {
                currentFieldDepth++;
            }

            if ("language".equals(name)) {
                if (!capturing) {
                    startField(name);
                }
                return;
            }
            if (!inItem) {
                return;
            }

            switch (name) {
                case "link":
                    if (!capturing) {
                        captureLink(attributes);
                        startField(name);
                    }
                    break;
                case "category":
                    if (!capturing) {
                        String term = trimToNull(attributes.getValue("term"));
                        if (term != null) {
                            item.addCategory(term);
                        }
                        startField(name);
                    }
                    break;
                case "thumbnail":
                    if (!capturing) {
                        String thumbnail = trimToNull(attributes.getValue("url"));
                        if (thumbnail == null) {
                            thumbnail = trimToNull(attributes.getValue("href"));
                        }
                        if (thumbnail != null && isBlank(item.thumbnail)) {
                            item.thumbnail = thumbnail;
                        }
                        startField(name);
                    }
                    break;
                case "content":
                case "enclosure":
                    if (!capturing) {
                        captureMedia(attributes);
                        startField(name);
                    }
                    break;
                case "title":
                case "description":
                case "summary":
                case "encoded":
                case "guid":
                case "id":
                case "pubDate":
                case "published":
                case "updated":
                case "date":
                    if (!capturing) {
                        startField(name);
                    }
                    break;
                default:
                    break;
            }
        }

        @Override
        public void characters(char[] ch, int start, int length) {
            if (currentField != null) {
                text.append(ch, start, length);
            }
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            String name = elementName(localName, qName);
            if (name.isEmpty()) {
                return;
            }

            if ("item".equals(name) || "entry".equals(name)) {
                if (inItem) {
                    Article article = buildArticle(
                            sourceId, sourceName, feedLanguage, item);
                    if (article != null) {
                        articles.add(article);
                    }
                }
                inItem = false;
                currentField = null;
                currentFieldDepth = 0;
                text.setLength(0);
                return;
            }
            if ("channel".equals(name)) {
                inChannel = false;
                currentField = null;
                currentFieldDepth = 0;
                return;
            }
            if ("feed".equals(name)) {
                inFeed = false;
                currentField = null;
                currentFieldDepth = 0;
                return;
            }

            if (currentField == null) {
                return;
            }

            if (name.equals(currentField) && currentFieldDepth <= 1) {
                String value = text.toString().trim();
                if (inItem) {
                    assignItemField(name, value);
                } else if ("language".equals(name) && (inChannel || inFeed)
                        && isBlank(feedLanguage) && !value.isEmpty()) {
                    feedLanguage = value;
                }
                currentField = null;
                currentFieldDepth = 0;
                text.setLength(0);
            } else if (currentFieldDepth > 0) {
                currentFieldDepth--;
            }
        }

        private void startField(String name) {
            if (currentField != null) {
                return;
            }
            currentField = name;
            currentFieldDepth = 1;
            text.setLength(0);
        }

        private void captureLink(Attributes attributes) {
            String href = trimToNull(attributes.getValue("href"));
            if (href == null) {
                return;
            }
            String rel = trimToNull(attributes.getValue("rel"));
            if (rel == null || rel.isEmpty() || "alternate".equalsIgnoreCase(rel)) {
                if (isBlank(item.link)) {
                    item.link = href;
                }
            } else if (isBlank(item.fallbackLink)) {
                item.fallbackLink = href;
            }
        }

        private void captureMedia(Attributes attributes) {
            String url = trimToNull(attributes.getValue("url"));
            if (url == null) {
                url = trimToNull(attributes.getValue("href"));
            }
            if (url == null || !isBlank(item.thumbnail)) {
                return;
            }
            String type = trimToNull(attributes.getValue("type"));
            String medium = trimToNull(attributes.getValue("medium"));
            boolean isImage = (type != null && type.toLowerCase(Locale.ROOT).startsWith("image/"))
                    || (medium != null && "image".equalsIgnoreCase(medium));
            if (isImage) {
                item.thumbnail = url;
            }
        }

        private void assignItemField(String name, String value) {
            switch (name) {
                case "title":
                    if (isBlank(item.title) && !value.isEmpty()) {
                        item.title = value;
                    }
                    break;
                case "description":
                case "summary":
                case "content":
                case "encoded":
                    if (isBlank(item.description) && !value.isEmpty()) {
                        item.description = value;
                    }
                    break;
                case "link":
                    if (isBlank(item.link) && !value.isEmpty()) {
                        item.link = value;
                    }
                    break;
                case "guid":
                case "id":
                    if (isBlank(item.guid) && !value.isEmpty()) {
                        item.guid = value;
                    }
                    break;
                case "pubDate":
                    if (isBlank(item.pubDate) && !value.isEmpty()) {
                        item.pubDate = value;
                    }
                    break;
                case "published":
                    if (isBlank(item.published) && !value.isEmpty()) {
                        item.published = value;
                    }
                    break;
                case "updated":
                    if (isBlank(item.updated) && !value.isEmpty()) {
                        item.updated = value;
                    }
                    break;
                case "date":
                    if (isBlank(item.date) && !value.isEmpty()) {
                        item.date = value;
                    }
                    break;
                case "language":
                    if (isBlank(item.language) && !value.isEmpty()) {
                        item.language = value;
                    }
                    break;
                case "category":
                    if (!value.isEmpty()) {
                        item.addCategory(value);
                    }
                    break;
                case "thumbnail":
                    if (isBlank(item.thumbnail) && !value.isEmpty()) {
                        item.thumbnail = value;
                    }
                    break;
                default:
                    break;
            }
        }

        private Article buildArticle(String sourceId, String sourceName, String feedLanguage,
                                     ItemState item) {
            String title = trimToNull(item.title);
            if (title == null) {
                return null;
            }

            String link = firstHttpUrl(item.link, item.fallbackLink);
            if (link == null && ArticleUrls.isHttpUrl(item.guid)) {
                link = item.guid.trim();
            }
            if (link == null) {
                return null;
            }

            String resolvedId = firstNonBlank(item.guid, item.link, item.fallbackLink, title);
            String resolvedDate = FeedDateParser.toIsoOrNull(
                    firstNonBlank(item.pubDate, item.published, item.updated, item.date));
            if (resolvedDate == null) {
                resolvedDate = FeedDateParser.nowIso();
            }

            String dedupKey = canonicalizeUrl(link);
            if (dedupKey == null || dedupKey.isEmpty()) {
                dedupKey = firstNonBlank(item.guid, title);
            }

            Article article = new Article();
            article.id = resolvedId;
            article.title = title;
            article.description = trimToNull(item.description);
            article.thumbnailUrl = trimToNull(item.thumbnail);
            article.articleUrl = link;
            article.sourceId = sourceId;
            article.sourceName = sourceName;
            article.publishedAt = resolvedDate;
            article.language = firstNonBlank(item.language, feedLanguage);
            article.fetchTimestamp = FeedDateParser.nowIso();
            article.dedupKey = dedupKey;
            article.categories.addAll(item.categories);
            return article;
        }

        private static String elementName(String localName, String qName) {
            if (localName != null && !localName.isEmpty()) {
                return localName;
            }
            return qName != null ? qName : "";
        }

        private static String trimToNull(String value) {
            if (value == null) {
                return null;
            }
            String trimmed = value.trim();
            return trimmed.isEmpty() ? null : trimmed;
        }

        private static boolean isBlank(String value) {
            return value == null || value.trim().isEmpty();
        }

        private static String firstNonBlank(String... values) {
            for (String value : values) {
                if (!isBlank(value)) {
                    return value.trim();
                }
            }
            return null;
        }

        private static String firstHttpUrl(String... values) {
            for (String value : values) {
                if (ArticleUrls.isHttpUrl(value)) {
                    return value.trim();
                }
            }
            return null;
        }

        /**
         * Canonicalizes a URL for deduplication purposes.
         * Normalizes scheme and host to lowercase, removes trailing slash,
         * but preserves path, query parameters, and fragment.
         */
        private static String canonicalizeUrl(String url) {
            if (url == null || url.isEmpty()) {
                return null;
            }
            try {
                URL u = new URL(url);
                String scheme = u.getProtocol().toLowerCase(Locale.ROOT);
                String host = u.getHost().toLowerCase(Locale.ROOT);
                int port = u.getPort();
                String path = u.getPath();
                if (path == null || path.isEmpty()) {
                    path = "/";
                }
                if (path.endsWith("/") && path.length() > 1) {
                    path = path.substring(0, path.length() - 1);
                }
                String query = u.getQuery();
                StringBuilder sb = new StringBuilder();
                sb.append(scheme).append("://").append(host);
                if (port > 0) {
                    sb.append(":").append(port);
                }
                sb.append(path);
                if (query != null && !query.isEmpty()) {
                    sb.append("?").append(query);
                }
                return sb.toString();
            } catch (Exception e) {
                return null;
            }
        }

        private static final class ItemState {
            String title;
            String description;
            String link;
            String fallbackLink;
            String pubDate;
            String published;
            String updated;
            String date;
            String language;
            String thumbnail;
            String guid;
            final List<String> categories = new ArrayList<>();

            void reset() {
                title = null;
                description = null;
                link = null;
                fallbackLink = null;
                pubDate = null;
                published = null;
                updated = null;
                date = null;
                language = null;
                thumbnail = null;
                guid = null;
                categories.clear();
            }

            void addCategory(String category) {
                String value = category == null ? null : category.trim();
                if (value != null && !value.isEmpty() && !categories.contains(value)) {
                    categories.add(value);
                }
            }
        }
    }
}
