package com.pocketledger.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.pocketledger.models.Article;
import com.pocketledger.repositories.ArticleRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class NewsPipelineDatabaseTest {

    private static final String DB_NAME = "pocket_ledger_news.db";

    private Context context;
    private NewsDatabaseHelper db;
    private String sourceId;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        db = NewsDatabaseHelper.get(context);
        sourceId = "test-source-" + UUID.randomUUID();
        NewsDatabaseHelper.Source source = new NewsDatabaseHelper.Source();
        source.id = sourceId;
        source.name = "Test Publisher";
        source.feedUrl = "https://example.com/feed.xml";
        source.language = "en";
        source.category = "world";
        source.enabled = false;
        source.createdAt = "1763300000000";
        db.upsertSource(source);
    }

    @After
    public void tearDown() {
        SQLiteDatabase raw = context.openOrCreateDatabase(DB_NAME, Context.MODE_PRIVATE, null);
        raw.delete("articles", "source_id=?", new String[]{sourceId});
        raw.delete("sources", "id=?", new String[]{sourceId});
        raw.close();
    }

    @Test
    public void sourceSelectionPersistsAndFetchStatusTracksFailures() {
        assertFalse(findSource().enabled);
        ArticleRepository repository = ArticleRepository.get(context);

        repository.setSourceEnabled(sourceId, true);
        assertTrue(findSource().enabled);
        repository.setSourceEnabled(sourceId, false);
        assertFalse(findSource().enabled);

        db.updateSourceFetch(sourceId, false, "2026-11-16T10:00:00.000Z");
        assertEquals(1, findSource().failureCount);
        db.updateSourceFetch(sourceId, false, "2026-11-16T11:00:00.000Z");
        assertEquals(2, findSource().failureCount);
        db.updateSourceFetch(sourceId, true, "2026-11-16T12:00:00.000Z");

        NewsDatabaseHelper.Source source = findSource();
        assertEquals(0, source.failureCount);
        assertEquals("2026-11-16T12:00:00.000Z", source.lastFetch);
        assertEquals("2026-11-16T12:00:00.000Z", source.lastAttempt);
    }

    @Test
    public void articlesAreInsertedRetrievedAndDeduplicated() {
        Article article = article("article-" + UUID.randomUUID());
        article.title = "Original title";
        article.description = "Original description";
        article.categories.add("World");
        article.articleUrl = "https://example.com/story";
        article.dedupKey = "dedup-" + UUID.randomUUID();

        assertEquals(1, db.upsertArticle(article, sourceId, "Test Publisher"));

        Article stored = findArticle(article.id);
        assertNotNull(stored);
        assertEquals("Original title", stored.title);
        assertEquals(sourceId, stored.sourceId);
        assertEquals("Test Publisher", stored.sourceName);
        assertTrue(stored.categories.contains("World"));
        assertNotNull(findArticleInCategory(article.id, "World"));

        Article duplicate = article("different-id-" + UUID.randomUUID());
        duplicate.title = "Replacement title";
        duplicate.description = "Improved description";
        duplicate.thumbnailUrl = "https://example.com/improved.jpg";
        duplicate.articleUrl = "https://other.example.com/story";
        duplicate.publishedAt = "2026-11-16T14:00:00.000Z";
        duplicate.dedupKey = article.dedupKey;

        assertEquals(2, db.upsertArticle(duplicate, "other-source", "Other Publisher"));

        Article updated = findArticle(article.id);
        assertNotNull(updated);
        assertEquals("Original title", updated.title);
        assertEquals(sourceId, updated.sourceId);
        assertEquals("https://example.com/story", updated.articleUrl);
        assertEquals("Improved description", updated.description);
        assertEquals("https://example.com/improved.jpg", updated.thumbnailUrl);
        assertEquals("2026-11-16T14:00:00.000Z", updated.publishedAt);

        int matches = 0;
        for (Article candidate : db.getArticles(10000)) {
            if (article.dedupKey.equals(candidate.dedupKey)) {
                matches++;
            }
        }
        assertEquals(1, matches);
    }

    @Test
    public void prunesArticlesOlderThanIsoCutoff() {
        Article old = article("old-" + UUID.randomUUID());
        old.articleUrl = "https://example.com/old";
        old.dedupKey = "old-dedup-" + UUID.randomUUID();
        old.fetchTimestamp = "2020-01-01T00:00:00.000Z";
        assertEquals(1, db.upsertArticle(old, sourceId, "Test Publisher"));

        db.pruneOldArticles(10000, 24L * 60 * 60 * 1000);

        assertNull(findArticle(old.id));
    }

    private NewsDatabaseHelper.Source findSource() {
        for (NewsDatabaseHelper.Source source : db.getAllSources()) {
            if (sourceId.equals(source.id)) {
                return source;
            }
        }
        throw new AssertionError("Test source not found");
    }

    private Article findArticle(String id) {
        for (Article article : db.getArticles(10000)) {
            if (id.equals(article.id)) {
                return article;
            }
        }
        return null;
    }

    private Article findArticleInCategory(String id, String category) {
        List<Article> articles = db.getArticlesByCategory(category, 10000);
        for (Article article : articles) {
            if (id.equals(article.id)) {
                return article;
            }
        }
        return null;
    }

    private Article article(String id) {
        Article article = new Article();
        article.id = id;
        article.title = "Title";
        article.description = "Description";
        article.articleUrl = "https://example.com/article";
        article.publishedAt = "2026-11-16T13:40:27.000Z";
        article.language = "en";
        article.fetchTimestamp = "1763300000000";
        return article;
    }
}
