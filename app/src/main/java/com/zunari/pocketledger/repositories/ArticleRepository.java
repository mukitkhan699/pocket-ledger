package com.zunari.pocketledger.repositories;

import android.content.Context;
import android.util.Log;

import com.zunari.pocketledger.database.NewsDatabaseHelper;
import com.zunari.pocketledger.models.Article;
import com.zunari.pocketledger.network.NewsClient;
import com.zunari.pocketledger.utils.DateUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Repository layer for the Explore news system. Coordinates parallel fetching
 * of enabled publisher feeds, local SQLite caching, category assignment, and
 * cache pruning. Reads and writes only {@code pocket_ledger_news.db}; never
 * touches the financial database.
 */
public class ArticleRepository {

    private static final String TAG = "ArticleRepository";

    private static volatile ArticleRepository instance;

    private final NewsDatabaseHelper db;
    private final NewsClient client;

    private ArticleRepository(Context context) {
        this.db = NewsDatabaseHelper.get(context);
        this.client = new NewsClient();
        initializeCatalogue(context);
    }

    public static ArticleRepository get(Context context) {
        if (instance == null) {
            synchronized (ArticleRepository.class) {
                if (instance == null) {
                    instance = new ArticleRepository(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private void initializeCatalogue(Context context) {
        List<NewsDatabaseHelper.Source> catalogue = loadCatalogue(context);
        if (catalogue.isEmpty()) {
            return;
        }
        db.upsertCatalogueSources(catalogue);
    }

    private List<NewsDatabaseHelper.Source> loadCatalogue(Context context) {
        List<NewsDatabaseHelper.Source> catalogue = new ArrayList<>();
        InputStream stream = null;
        try {
            stream = context.getResources().openRawResource(
                    com.zunari.pocketledger.R.raw.publisher_catalogue);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int read;
            while ((read = stream.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            JSONArray records = new JSONArray(buffer.toString("UTF-8"));
            long createdAt = System.currentTimeMillis();
            for (int i = 0; i < records.length(); i++) {
                JSONObject record = records.getJSONObject(i);
                String id = record.optString("id", "").trim();
                String name = record.optString("name", "").trim();
                String feedUrl = record.optString("feed_url", "").trim();
                String language = record.optString("language", "").trim();
                String category = record.optString("category", "").trim();
                if (id.isEmpty() || name.isEmpty() || feedUrl.isEmpty()
                        || language.isEmpty() || category.isEmpty()) {
                    Log.w(TAG, "Skipping incomplete catalogue record at index " + i);
                    continue;
                }
                NewsDatabaseHelper.Source source = new NewsDatabaseHelper.Source();
                source.id = id;
                source.name = name;
                source.feedUrl = feedUrl;
                source.language = language;
                source.category = category;
                source.enabled = false;
                source.createdAt = String.valueOf(createdAt);
                catalogue.add(source);
            }
        } catch (IOException | JSONException e) {
            Log.e(TAG, "Unable to load publisher catalogue", e);
        } finally {
            if (stream != null) {
                try {
                    stream.close();
                } catch (IOException ignored) {
                    // nothing to do
                }
            }
        }
        return catalogue;
    }

    /* ------------------------------------------------- refresh */

    public RefreshResult refresh() {
        List<NewsDatabaseHelper.Source> sources = db.getEnabledSources();
        if (sources.isEmpty()) {
            Log.i(TAG, "refresh skipped: no enabled sources");
            return new RefreshResult(true, 0, 0, new ArrayList<>());
        }

        Log.i(TAG, "refresh started: sources=" + sources.size());
        Map<String, Boolean> perSource = new ConcurrentHashMap<>();
        int[] totalInserted = {0};
        int[] totalUpdated = {0};
        CountDownLatch latch = new CountDownLatch(sources.size());
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(sources.size(), 6));

        for (final NewsDatabaseHelper.Source source : sources) {
            pool.execute(() -> {
                try {
                    NewsClient.FetchResult result = client.fetchResult(
                            source.id, source.name, source.feedUrl);
                    int parsed = result.articles.size();
                    Set<String> uniqueIds = new HashSet<>();
                    Set<String> uniqueDedupKeys = new HashSet<>();
                    for (Article article : result.articles) {
                        if (article.id != null) {
                            uniqueIds.add(article.id);
                        }
                        if (article.dedupKey != null) {
                            uniqueDedupKeys.add(article.dedupKey);
                        }
                    }
                    Log.i(TAG, "diagnostics source=" + source.id
                            + " parsed=" + parsed
                            + " uniqueIds=" + uniqueIds.size()
                            + " uniqueDedupKeys=" + uniqueDedupKeys.size());
                    int inserted = 0;
                    int updated = 0;
                    int ignored = 0;
                    for (Article article : result.articles) {
                        if (!article.isValid()) {
                            ignored++;
                            continue;
                        }
                        int outcome = insertAndCategorize(article, source);
                        if (outcome == 1) {
                            inserted++;
                        } else if (outcome == 2) {
                            updated++;
                        } else {
                            ignored++;
                        }
                    }
                    db.updateSourceFetch(source.id, result.success, DateUtils.nowIso());

                    String details = "feed source=" + source.id
                            + " name=" + source.name
                            + " status=" + result.httpStatus
                            + " bytes=" + result.responseBytes
                            + " parsed=" + parsed
                            + " inserted=" + inserted
                            + " updated=" + updated
                            + " ignored=" + ignored;
                    if (result.success) {
                        Log.i(TAG, details);
                    } else {
                        Log.w(TAG, details + " error=" + result.error);
                    }

                    perSource.put(source.id, result.success);
                    synchronized (this) {
                        totalInserted[0] += inserted;
                        totalUpdated[0] += updated;
                    }
                } catch (Exception e) {
                    db.updateSourceFetch(source.id, false, DateUtils.nowIso());
                    perSource.put(source.id, false);
                    Log.w(TAG, "feed source=" + source.id
                            + " name=" + source.name + " exception=" + e.getClass().getSimpleName(),
                            e);
                } finally {
                    latch.countDown();
                }
            });
        }

        boolean completed = false;
        try {
            completed = latch.await(120, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            pool.shutdownNow();
        }
        if (!completed) {
            for (NewsDatabaseHelper.Source source : sources) {
                perSource.putIfAbsent(source.id, false);
            }
        }

        boolean allOk = true;
        List<String> failures = new ArrayList<>();
        for (Map.Entry<String, Boolean> entry : perSource.entrySet()) {
            if (!entry.getValue()) {
                allOk = false;
                failures.add(entry.getKey());
            }
        }

        // Automate cache retention after every refresh, successful or partial.
        if (allOk || totalInserted[0] > 0 || totalUpdated[0] > 0) {
            pruneCache(300, 14L * 24 * 60 * 60 * 1000);
        }

        Log.i(TAG, "refresh finished: inserted=" + totalInserted[0]
                + " updated=" + totalUpdated[0] + " failures=" + failures.size());
        return new RefreshResult(allOk, totalInserted[0], totalUpdated[0], failures);
    }

    public RefreshResult refreshSource(String sourceId) {
        List<NewsDatabaseHelper.Source> all = db.getAllSources();
        NewsDatabaseHelper.Source target = null;
        for (NewsDatabaseHelper.Source source : all) {
            if (source.id.equals(sourceId)) {
                target = source;
                break;
            }
        }
        if (target == null) {
            return new RefreshResult(false, 0, 0, new ArrayList<>());
        }

        try {
            NewsClient.FetchResult result = client.fetchResult(
                    target.id, target.name, target.feedUrl);
            int parsed = result.articles.size();
            int inserted = 0;
            int updated = 0;
            int ignored = 0;
            for (Article article : result.articles) {
                if (!article.isValid()) {
                    ignored++;
                    continue;
                }
                int outcome = insertAndCategorize(article, target);
                if (outcome == 1) {
                    inserted++;
                } else if (outcome == 2) {
                    updated++;
                } else {
                    ignored++;
                }
            }
            db.updateSourceFetch(target.id, result.success, DateUtils.nowIso());

            String details = "feed source=" + target.id
                    + " name=" + target.name
                    + " status=" + result.httpStatus
                    + " bytes=" + result.responseBytes
                    + " parsed=" + parsed
                    + " inserted=" + inserted
                    + " updated=" + updated
                    + " ignored=" + ignored;
            if (result.success) {
                Log.i(TAG, details);
            } else {
                Log.w(TAG, details + " error=" + result.error);
            }

            List<String> failures = result.success
                    ? new ArrayList<>()
                    : new ArrayList<>(Collections.singletonList(sourceId));
            return new RefreshResult(result.success, inserted, updated, failures);
        } catch (Exception e) {
            db.updateSourceFetch(target.id, false, DateUtils.nowIso());
            Log.w(TAG, "feed source=" + target.id
                    + " name=" + target.name + " exception=" + e.getClass().getSimpleName(), e);
            return new RefreshResult(false, 0, 0, new ArrayList<>(Collections.singletonList(sourceId)));
        }
    }

    private synchronized int insertAndCategorize(Article article, NewsDatabaseHelper.Source source) {
        if (article.categories == null || article.categories.isEmpty()) {
            assignFallbackCategories(article, source);
        }
        return db.upsertArticle(article, source.id, source.name);
    }

    private void assignFallbackCategories(Article article, NewsDatabaseHelper.Source source) {
        String text = (article.title + " " + (article.description != null ? article.description : "")).toLowerCase(Locale.ROOT);
        if (source.category != null) {
            article.categories.add(source.category);
        }
        if (text.contains("market") || text.contains("stock") || text.contains("share")) {
            if (!article.categories.contains("markets")) {
                article.categories.add("markets");
            }
        }
        if (text.contains("economy") || text.contains("economic") || text.contains("inflation") || text.contains("gdp")) {
            if (!article.categories.contains("economy")) {
                article.categories.add("economy");
            }
        }
        if (text.contains("business") || text.contains("company") || text.contains("corporate")) {
            if (!article.categories.contains("business")) {
                article.categories.add("business");
            }
        }
        if (text.contains("technology") || text.contains("tech") || text.contains("software") || text.contains("startup")) {
            if (!article.categories.contains("technology")) {
                article.categories.add("technology");
            }
        }
        if (text.contains("money") || text.contains("finance") || text.contains("bank") || text.contains("currency")) {
            if (!article.categories.contains("money")) {
                article.categories.add("money");
            }
        }
        if (text.contains("world") || text.contains("international") || text.contains("global")) {
            if (!article.categories.contains("world")) {
                article.categories.add("world");
            }
        }
        if (article.categories.isEmpty()) {
            article.categories.add("world");
        }
    }

    /* ------------------------------------------------- cached reads */

    public List<Article> getCachedArticles(int limit) {
        return db.getArticles(limit);
    }

    public List<Article> getArticlesByCategory(String category, int limit) {
        return db.getArticlesByCategory(category, limit);
    }

    public List<Article> searchCachedArticles(String query, int limit) {
        return db.searchArticles(query, limit);
    }

    public int getArticleCount() {
        List<Article> all = db.getArticles(10000);
        return all.size();
    }

    public int pruneCache(int maxArticles, long maxAgeMillis) {
        return db.pruneOldArticles(maxArticles, maxAgeMillis);
    }

    public List<NewsDatabaseHelper.Source> getSources() {
        return db.getAllSources();
    }

    public List<NewsDatabaseHelper.Source> getEnabledSources() {
        return db.getEnabledSources();
    }

    public void setSourceEnabled(String sourceId, boolean enabled) {
        List<NewsDatabaseHelper.Source> all = db.getAllSources();
        for (NewsDatabaseHelper.Source s : all) {
            if (s.id.equals(sourceId)) {
                s.enabled = enabled;
                db.upsertSource(s);
                break;
            }
        }
    }

    /* ------------------------------------------------- result */

    public static class RefreshResult {
        public final boolean success;
        public final int articlesInserted;
        public final int articlesUpdated;
        public final List<String> failedSources;

        public RefreshResult(boolean success, int articlesInserted, int articlesUpdated,
                             List<String> failedSources) {
            this.success = success;
            this.articlesInserted = articlesInserted;
            this.articlesUpdated = articlesUpdated;
            this.failedSources = failedSources != null ? failedSources : new ArrayList<>();
        }

        public RefreshResult(boolean success, int articlesInserted, List<String> failedSources) {
            this(success, articlesInserted, 0, failedSources);
        }

        public boolean hasFailures() {
            return failedSources != null && !failedSources.isEmpty();
        }
    }
}
