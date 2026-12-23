package com.zunari.pocketledger.models;

import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/**
 * A single news article fetched from a publisher RSS/Atom feed and cached
 * locally in {@code pocket_ledger_news.db}.
 */
public class Article {

    public String id;
    public String title;
    public String description;
    public String thumbnailUrl;
    public String articleUrl;
    public String sourceId;
    public String sourceName;
    public String publishedAt;
    public String language;
    public List<String> categories;
    public String fetchTimestamp;
    public String dedupKey;

    public Article() {
        categories = new ArrayList<>();
    }

    /**
     * An article is valid only when it has an id, a non-empty title, and a
     * non-empty article URL. Articles without a URL cannot be opened in the
     * article detail view.
     */
    public boolean isValid() {
        return id != null && !id.isEmpty()
                && title != null && !title.isEmpty()
                && articleUrl != null && !articleUrl.isEmpty();
    }

    public static Article fromCursor(Cursor c) {
        Article a = new Article();
        a.id = c.getString(c.getColumnIndexOrThrow("id"));
        a.title = getNullable(c, "title");
        a.description = getNullable(c, "description");
        a.thumbnailUrl = getNullable(c, "thumbnail_url");
        a.articleUrl = c.getString(c.getColumnIndexOrThrow("article_url"));
        a.sourceId = c.getString(c.getColumnIndexOrThrow("source_id"));
        a.sourceName = getNullable(c, "source_name");
        a.publishedAt = c.getString(c.getColumnIndexOrThrow("published_at"));
        a.language = getNullable(c, "language");
        a.fetchTimestamp = c.getString(c.getColumnIndexOrThrow("fetch_timestamp"));
        a.dedupKey = c.getString(c.getColumnIndexOrThrow("dedup_key"));

        String cats = getNullable(c, "categories");
        if (cats != null && !cats.isEmpty()) {
            String[] parts = cats.split(",");
            for (String part : parts) {
                if (!part.isEmpty()) {
                    a.categories.add(part);
                }
            }
        }
        return a;
    }

    private static String getNullable(Cursor c, String column) {
        int index = c.getColumnIndex(column);
        if (index < 0 || c.isNull(index)) {
            return null;
        }
        return c.getString(index);
    }

    public String categoriesCsv() {
        if (categories == null || categories.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < categories.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(categories.get(i));
        }
        return sb.toString();
    }
}
