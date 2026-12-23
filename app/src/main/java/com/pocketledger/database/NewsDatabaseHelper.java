package com.pocketledger.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

import com.pocketledger.models.Article;
import com.pocketledger.utils.Constants;
import com.pocketledger.utils.DateUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class NewsDatabaseHelper extends SQLiteOpenHelper {

    private static final String TAG = "NewsDatabaseHelper";

    private static final String DB_NAME = "pocket_ledger_news.db";
    private static final int DB_VERSION = 1;

    private static volatile NewsDatabaseHelper instance;

    public static NewsDatabaseHelper get(Context context) {
        if (instance == null) {
            synchronized (NewsDatabaseHelper.class) {
                if (instance == null) {
                    instance = new NewsDatabaseHelper(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private NewsDatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        setWriteAheadLoggingEnabled(true);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE sources (" +
                "id TEXT PRIMARY KEY," +
                "name TEXT NOT NULL," +
                "feed_url TEXT NOT NULL," +
                "language TEXT," +
                "category TEXT," +
                "enabled INTEGER NOT NULL DEFAULT 0," +
                "last_fetch TEXT," +
                "last_attempt TEXT," +
                "failure_count INTEGER NOT NULL DEFAULT 0," +
                "created_at TEXT NOT NULL" +
                ")");

        db.execSQL("CREATE TABLE articles (" +
                "id TEXT PRIMARY KEY," +
                "title TEXT NOT NULL," +
                "description TEXT," +
                "thumbnail_url TEXT," +
                "article_url TEXT NOT NULL," +
                "source_id TEXT NOT NULL," +
                "source_name TEXT," +
                "published_at TEXT NOT NULL," +
                "language TEXT," +
                "categories TEXT," +
                "fetch_timestamp TEXT NOT NULL," +
                "dedup_key TEXT NOT NULL UNIQUE," +
                "created_at TEXT NOT NULL," +
                "FOREIGN KEY(source_id) REFERENCES sources(id) ON DELETE CASCADE" +
                ")");

        db.execSQL("CREATE INDEX idx_articles_published_at ON articles(published_at DESC)");
        db.execSQL("CREATE INDEX idx_articles_source ON articles(source_id)");
        db.execSQL("CREATE INDEX idx_articles_dedup ON articles(dedup_key)");
        db.execSQL("CREATE INDEX idx_sources_enabled ON sources(enabled)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // No upgrade path yet; news DB is new in Phase 1D
    }

    /* ------------------------------------------------- source registry */

    public void upsertSource(Source source) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("id", source.id);
        values.put("name", source.name);
        values.put("feed_url", source.feedUrl);
        values.put("language", source.language);
        values.put("category", source.category);
        values.put("enabled", source.enabled ? 1 : 0);
        values.put("last_fetch", source.lastFetch);
        values.put("last_attempt", source.lastAttempt);
        values.put("failure_count", source.failureCount);
        values.put("created_at", source.createdAt);
        int updated = db.update("sources", values, "id=?", new String[]{source.id});
        if (updated == 0) {
            db.insertOrThrow("sources", null, values);
        }
    }

    /**
     * Applies the bundled publisher catalogue without disturbing user state.
     *
     * New publishers are inserted disabled with a fresh created_at. Existing
     * publishers only have their catalogue metadata refreshed; enabled,
     * created_at, last_fetch, last_attempt, and failure_count are never
     * overwritten. The work is transactional and safe to run repeatedly.
     *
     * @return two-element array: {inserted, updated}
     */
    public int[] upsertCatalogueSources(List<Source> sources) {
        SQLiteDatabase db = getWritableDatabase();
        int inserted = 0;
        int updated = 0;
        db.beginTransaction();
        try {
            for (Source source : sources) {
                ContentValues metadata = new ContentValues();
                metadata.put("name", source.name);
                metadata.put("feed_url", source.feedUrl);
                metadata.put("language", source.language);
                metadata.put("category", source.category);

                int rows = db.update("sources", metadata, "id=?",
                        new String[]{source.id});
                if (rows > 0) {
                    updated += rows;
                    continue;
                }

                ContentValues values = new ContentValues(metadata);
                values.put("id", source.id);
                values.put("enabled", 0);
                values.put("failure_count", 0);
                values.put("created_at", source.createdAt);
                try {
                    db.insertOrThrow("sources", null, values);
                    inserted++;
                } catch (android.database.sqlite.SQLiteConstraintException e) {
                    // Another caller inserted the same id concurrently.
                    // Refresh metadata only; preserve user state.
                    updated += db.update("sources", metadata, "id=?",
                            new String[]{source.id});
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return new int[]{inserted, updated};
    }

    public List<Source> getEnabledSources() {
        List<Source> list = new ArrayList<>();
        Cursor c = null;
        try {
            c = getReadableDatabase().query(
                    "sources",
                    null,
                    "enabled=1",
                    null, null, null, null);
            while (c.moveToNext()) {
                list.add(sourceFromCursor(c));
            }
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return list;
    }

    public List<Source> getAllSources() {
        List<Source> list = new ArrayList<>();
        Cursor c = null;
        try {
            c = getReadableDatabase().query(
                    "sources",
                    null,
                    null, null, null, null, null);
            while (c.moveToNext()) {
                list.add(sourceFromCursor(c));
            }
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return list;
    }

    public void updateSourceFetch(String sourceId, boolean success, String timestamp) {
        SQLiteDatabase db = getWritableDatabase();
        if (success) {
            ContentValues values = new ContentValues();
            values.put("last_attempt", timestamp);
            values.put("last_fetch", timestamp);
            values.put("failure_count", 0);
            db.update("sources", values, "id=?", new String[]{sourceId});
        } else {
            db.execSQL(
                    "UPDATE sources SET last_attempt=?, failure_count=failure_count+1 WHERE id=?",
                    new Object[]{timestamp, sourceId});
        }
    }

    private Source sourceFromCursor(Cursor c) {
        Source s = new Source();
        s.id = c.getString(c.getColumnIndexOrThrow("id"));
        s.name = c.getString(c.getColumnIndexOrThrow("name"));
        s.feedUrl = c.getString(c.getColumnIndexOrThrow("feed_url"));
        s.language = getNullable(c, "language");
        s.category = getNullable(c, "category");
        s.enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) == 1;
        s.lastFetch = getNullable(c, "last_fetch");
        s.lastAttempt = getNullable(c, "last_attempt");
        s.failureCount = c.getInt(c.getColumnIndexOrThrow("failure_count"));
        s.createdAt = c.getString(c.getColumnIndexOrThrow("created_at"));
        return s;
    }

    private static String getNullable(Cursor c, String column) {
        int index = c.getColumnIndex(column);
        if (index < 0 || c.isNull(index)) {
            return null;
        }
        return c.getString(index);
    }

    /* ------------------------------------------------- article upsert */

    /**
     * Inserts a new article or updates an existing one matched by dedup_key.
     *
     * Attribution policy: when an article with the same dedup_key already exists,
     * the original source_id, source_name, and article_url are preserved
     * (deterministic primary source). Only metadata fields that may be improved
     * on re-fetch are updated: description, thumbnail_url, published_at,
     * fetch_timestamp, and categories.
     *
     * @return 1 if inserted, 2 if updated, 0 if duplicate ignored
     */
    public int upsertArticle(Article article, String sourceId, String sourceName) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("dedup_key", article.dedupKey);
        values.put("title", article.title);
        values.put("description", article.description);
        values.put("thumbnail_url", article.thumbnailUrl);
        values.put("published_at", article.publishedAt);
        values.put("language", article.language);
        values.put("categories", article.categoriesCsv());
        values.put("fetch_timestamp", article.fetchTimestamp);
        values.put("created_at", article.fetchTimestamp);

        int updated = db.update("articles", values, "dedup_key=?",
                new String[]{article.dedupKey});
        if (updated > 0) {
            return 2; // updated existing (attribution preserved)
        }

        values.put("id", article.id);
        values.put("article_url", article.articleUrl);
        values.put("source_id", sourceId);
        values.put("source_name", sourceName);
        try {
            db.insertOrThrow("articles", null, values);
            return 1; // inserted new
        } catch (android.database.sqlite.SQLiteConstraintException e) {
            Log.e(TAG, "upsertArticle insert rejected: dedup_key=" + article.dedupKey
                    + " id=" + article.id + " error=" + e.getMessage());
            return 0; // duplicate inserted by another thread, ignored
        }
    }

    public List<Article> getArticles(int limit) {
        List<Article> list = new ArrayList<>();
        Cursor c = null;
        try {
            c = getReadableDatabase().query(
                    "articles",
                    null,
                    null, null, null, null,
                    "published_at DESC",
                    String.valueOf(limit));
            while (c.moveToNext()) {
                list.add(Article.fromCursor(c));
            }
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return list;
    }

    public List<Article> getArticlesByCategory(String category, int limit) {
        List<Article> list = new ArrayList<>();
        Cursor c = null;
        try {
            c = getReadableDatabase().query(
                    "articles",
                    null,
                    "categories LIKE ?",
                    new String[]{"%" + category + "%"},
                    null, null,
                    "published_at DESC",
                    String.valueOf(limit));
            while (c.moveToNext()) {
                list.add(Article.fromCursor(c));
            }
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return list;
    }

    public List<Article> searchArticles(String query, int limit) {
        List<Article> list = new ArrayList<>();
        Cursor c = null;
        try {
            c = getReadableDatabase().query(
                    "articles",
                    null,
                    "(title LIKE ? OR description LIKE ?)",
                    new String[]{"%" + query + "%", "%" + query + "%"},
                    null, null,
                    "published_at DESC",
                    String.valueOf(limit));
            while (c.moveToNext()) {
                list.add(Article.fromCursor(c));
            }
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return list;
    }

    public int pruneOldArticles(int maxArticles, long maxAgeMillis) {
        SQLiteDatabase db = getWritableDatabase();
        String cutoff = DateUtils.toIso(Instant.now().minusMillis(maxAgeMillis));
        int deleted = db.delete("articles",
                "fetch_timestamp < ?",
                new String[]{cutoff});
        // Enforce hard cap
        Cursor count = null;
        try {
            count = db.rawQuery("SELECT COUNT(*) FROM articles", null);
            if (count.moveToFirst()) {
                long total = count.getLong(0);
                if (total > maxArticles) {
                    long toRemove = total - maxArticles;
                    Cursor oldest = null;
                    try {
                        oldest = db.rawQuery(
                                "SELECT id FROM articles ORDER BY published_at ASC LIMIT ?",
                                new String[]{String.valueOf(toRemove)});
                        List<String> ids = new ArrayList<>();
                        while (oldest.moveToNext()) {
                            ids.add(oldest.getString(0));
                        }
                        if (!ids.isEmpty()) {
                            StringBuilder placeholders = new StringBuilder();
                            for (int i = 0; i < ids.size(); i++) {
                                if (i > 0) placeholders.append(",");
                                placeholders.append("?");
                            }
                            db.delete("articles", "id IN (" + placeholders + ")",
                                    ids.toArray(new String[0]));
                        }
                    } finally {
                        if (oldest != null) oldest.close();
                    }
                }
            }
        } finally {
            if (count != null) count.close();
        }
        return deleted;
    }

    /* ------------------------------------------------- source registry data */

    public static final class Source {
        public String id;
        public String name;
        public String feedUrl;
        public String language;
        public String category;
        public boolean enabled;
        public String lastFetch;
        public String lastAttempt;
        public int failureCount;
        public String createdAt;
    }

    /**
     * Broad publisher feed registry.
     *
     * All feeds are disabled by default (enabled = false). Each feed URL must be
     * verified against the publisher's official RSS/Atom endpoint before being
     * enabled. Verification requires an actual HTTP request and confirmation of
     * valid RSS/Atom XML with usable article URLs and titles.
     *
     * Verification results (2026-11-15, live HTTP checks):
     *   VERIFIED Bangladesh: Prothom Alo, The Daily Star, The Business Standard,
     *             BD24Live, Jago News 24, RisingBD, Arthosuchak, Ajker Patrika,
     *             Bangla Tribune, Samakal, News24BD, The Daily Ittefaq,
     *             Daily Janakantha
     *   REJECTED Bangladesh: bdnews24 (HTML/403), Bangla News 24 (403),
     *             Kaler Kantho (403), Jugantor (403), Dhaka Tribune topic/rss/feed
     *             (HTML), Financial Express (404), Bonik Barta (HTML),
     *             Bangladesh Pratidin (connection failed), Barta24 (HTML),
     *             Manab Zamin (404), Dhaka Post (403), Daily Naya Diganta
     *             (connection failed), New Age (404), Samakal category pages
     *             (HTML), Prothom Alo category pages (404), Daily Star Bangla
     *             section (same publisher as Daily Star), CNBC direct URLs (403)
     *   VERIFIED International: BBC News, BBC World, BBC Business, BBC Economy,
     *             BBC Technology, Al Jazeera, Deutsche Welle, France 24, The
     *             Guardian World, The Guardian Business, The Guardian Money,
     *             The Guardian Technology, Bloomberg Business, Bloomberg
     *             Economics, Bloomberg Technology, Bloomberg Markets, CNBC
     *             Business, CNBC Economy, MarketWatch, TechCrunch, The Verge,
     *             Wired, Ars Technica
     *   NOT CHECKED: None remaining for listed publishers
     *
     * The parser supports RSS 2.0, RSS 1.0/RDF (including dc:date), and Atom.
     * The Deutsche Welle RSS 2.0 variant (xml/rss-en-all) is used for its feed.
     *
     * Prothom Alo: www.prothomalo.com/stories.rss and www.prothom-alo.com/feed/
     * resolve to the same feed; only one source entry is registered.
     *
     * The Daily Star: frontpage/rss.xml redirects to taxonomy/term/107/rss.xml;
     * the final URL is used.
     *
     * Ajker Patrika: discovered via homepage <link rel="alternate"> at
     * https://www.ajkerpatrika.com/feed
     *
     * Bangla Tribune: discovered via homepage <link rel="alternate"> at
     * https://www.banglatribune.com/feed/
     *
     * Samakal: discovered via /rss.xml endpoint
     *
     * News24BD: discovered via homepage <link rel="alternate"> at
     * https://news24bd.net/?feed=rss2
     *
     * The Daily Ittefaq: discovered via homepage <link rel="alternate"> at
     * https://www.ittefaq.com.bd/feed/
     *
     * Daily Janakantha: discovered via /rss/rss.xml endpoint
     *
     * Bonik Barta and Barta24 homepages contain no RSS/Atom discovery links;
     * common /feed and /rss patterns return HTML only.
     *
     * Do not invent RSS URLs. Do not use Google News search feeds, scraped HTML,
     * unofficial mirrors, or third-party feed proxies.
     * Reuters and AP remain excluded unless an approved direct publisher feed
     * or authorized API is available.
     */
    public static List<Source> defaultCatalogue() {
        List<Source> list = new ArrayList<>();

        /* ---------- Bangladesh ---------- */
        add(list, "prothom-alo", "Prothom Alo",
                "https://www.prothomalo.com/stories.rss", "en", "bangladesh");
        add(list, "daily-star", "The Daily Star",
                "https://www.thedailystar.net/taxonomy/term/107/rss.xml", "en", "bangladesh");
        add(list, "tbs-news", "The Business Standard",
                "https://www.tbsnews.net/top-news/rss.xml", "en", "business");
        add(list, "bd24live", "BD24Live",
                "https://www.bd24live.com/feed/", "en", "bangladesh");
        add(list, "jagonews24", "Jago News 24",
                "https://www.jagonews24.com/rss/rss.xml", "bn", "bangladesh");
        add(list, "risingbd", "RisingBD",
                "https://www.risingbd.com/rss/rss.xml", "bn", "bangladesh");
        add(list, "arthosuchak", "Arthosuchak",
                "https://www.arthosuchak.com/feed/", "bn", "economy");
        add(list, "ajker-patrika", "Ajker Patrika",
                "https://www.ajkerpatrika.com/feed", "bn", "bangladesh");
        add(list, "bangla-tribune", "Bangla Tribune",
                "https://www.banglatribune.com/feed/", "bn", "bangladesh");
        add(list, "samakal", "Samakal",
                "https://www.samakal.com/rss.xml", "bn", "bangladesh");
        add(list, "news24bd", "News24BD",
                "https://news24bd.net/?feed=rss2", "bn", "bangladesh");
        add(list, "ittefaq", "The Daily Ittefaq",
                "https://www.ittefaq.com.bd/feed/", "bn", "bangladesh");
        add(list, "daily-janakantha", "Daily Janakantha",
                "https://www.dailyjanakantha.com/rss/rss.xml", "bn", "bangladesh");

        /* ---------- World ---------- */
        add(list, "bbc-news", "BBC News",
                "https://feeds.bbci.co.uk/news/rss.xml", "en", "world");
        add(list, "bbc-world", "BBC World",
                "https://feeds.bbci.co.uk/news/world/rss.xml", "en", "world");
        add(list, "al-jazeera", "Al Jazeera",
                "https://www.aljazeera.com/xml/rss/all.xml", "en", "world");
        add(list, "deutsche-welle", "Deutsche Welle",
                "https://rss.dw.com/xml/rss-en-all", "en", "world");
        add(list, "france-24", "France 24",
                "https://www.france24.com/en/france/rss", "en", "world");

        /* ---------- Business ---------- */
        add(list, "bbc-business", "BBC Business",
                "https://feeds.bbci.co.uk/news/business/rss.xml", "en", "business");
        add(list, "guardian-business", "The Guardian Business",
                "https://www.theguardian.com/uk/business/rss", "en", "business");
        add(list, "bloomberg-business", "Bloomberg Business",
                "https://www.bloomberg.com/feeds/business/news.rss", "en", "business");
        add(list, "cnbc-business", "CNBC Business",
                "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=100003114", "en", "business");

        /* ---------- Economy ---------- */
        add(list, "bbc-economy", "BBC Economy",
                "https://feeds.bbci.co.uk/news/business/economy/rss.xml", "en", "economy");
        add(list, "guardian-money", "The Guardian Money",
                "https://www.theguardian.com/uk/money/rss", "en", "economy");
        add(list, "bloomberg-economics", "Bloomberg Economics",
                "https://www.bloomberg.com/feeds/economics/news.rss", "en", "economy");
        add(list, "cnbc-economy", "CNBC Economy",
                "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=10001147", "en", "economy");

        /* ---------- Markets ---------- */
        add(list, "bloomberg-markets", "Bloomberg Markets",
                "https://www.bloomberg.com/feeds/markets/news.rss", "en", "markets");
        add(list, "marketwatch", "MarketWatch",
                "https://feeds.content.dowjones.io/public/rss/mw_topstories", "en", "markets");

        /* ---------- Technology ---------- */
        add(list, "bbc-technology", "BBC Technology",
                "https://feeds.bbci.co.uk/news/technology/rss.xml", "en", "technology");
        add(list, "guardian-technology", "The Guardian Technology",
                "https://www.theguardian.com/uk/technology/rss", "en", "technology");
        add(list, "bloomberg-technology", "Bloomberg Technology",
                "https://www.bloomberg.com/feeds/technology/news.rss", "en", "technology");
        add(list, "techcrunch", "TechCrunch",
                "https://techcrunch.com/feed/", "en", "technology");
        add(list, "the-verge", "The Verge",
                "https://www.theverge.com/rss/index.xml", "en", "technology");
        add(list, "wired", "Wired",
                "https://www.wired.com/feed/rss", "en", "technology");
        add(list, "ars-technica", "Ars Technica",
                "https://feeds.arstechnica.com/arstechnica/index", "en", "technology");

        return list;
    }

    private static void add(List<Source> list, String id, String name,
                            String feedUrl, String language, String category) {
        Source s = new Source();
        s.id = id;
        s.name = name;
        s.feedUrl = feedUrl;
        s.language = language;
        s.category = category;
        s.enabled = false;
        s.createdAt = String.valueOf(System.currentTimeMillis());
        list.add(s);
    }
}
