package com.zunari.pocketledger.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.zunari.pocketledger.utils.ArticleUrls;

import java.util.List;

/**
 * Unit tests for the publisher catalogue integrity. All catalogue entries must
 * have valid fields and valid HTTP feed URLs. All entries are disabled by
 * default (opt-in).
 */
public class NewsCatalogueTest {

    @Test
    public void defaultCatalogueIsNonEmpty() {
        List<NewsDatabaseHelper.Source> catalogue = NewsDatabaseHelper.defaultCatalogue();
        assertNotNull(catalogue);
        assertTrue(catalogue.size() > 0);
    }

    @Test
    public void allCatalogueEntriesHaveValidFields() {
        List<NewsDatabaseHelper.Source> catalogue = NewsDatabaseHelper.defaultCatalogue();
        for (NewsDatabaseHelper.Source source : catalogue) {
            assertNotNull("id must not be null", source.id);
            assertFalse("id must not be empty", source.id.isEmpty());
            assertNotNull("name must not be null", source.name);
            assertFalse("name must not be empty", source.name.isEmpty());
            assertNotNull("feed_url must not be null", source.feedUrl);
            assertFalse("feed_url must not be empty", source.feedUrl.isEmpty());
            assertNotNull("language must not be null", source.language);
            assertFalse("language must not be empty", source.language.isEmpty());
            assertNotNull("category must not be null", source.category);
            assertFalse("category must not be empty", source.category.isEmpty());
        }
    }

    @Test
    public void allCatalogueFeedUrlsAreValidHttp() {
        List<NewsDatabaseHelper.Source> catalogue = NewsDatabaseHelper.defaultCatalogue();
        for (NewsDatabaseHelper.Source source : catalogue) {
            assertTrue("Invalid feed URL for " + source.name + ": " + source.feedUrl,
                    ArticleUrls.isHttpUrl(source.feedUrl));
        }
    }

    @Test
    public void allCatalogueEntriesAreDisabledByDefault() {
        List<NewsDatabaseHelper.Source> catalogue = NewsDatabaseHelper.defaultCatalogue();
        for (NewsDatabaseHelper.Source source : catalogue) {
            assertFalse("Publisher must be opt-in (disabled by default): " + source.name,
                    source.enabled);
        }
    }

    @Test
    public void defaultCatalogueHasExpectedProviders() {
        List<NewsDatabaseHelper.Source> catalogue = NewsDatabaseHelper.defaultCatalogue();
        List<String> ids = new java.util.ArrayList<>();
        for (NewsDatabaseHelper.Source source : catalogue) {
            ids.add(source.id);
        }
        assertTrue("prothom-alo should be in catalogue", ids.contains("prothom-alo"));
        assertTrue("daily-star should be in catalogue", ids.contains("daily-star"));
        assertTrue("bbc-news should be in catalogue", ids.contains("bbc-news"));
        assertTrue("techcrunch should be in catalogue", ids.contains("techcrunch"));
    }

    @Test
    public void defaultCatalogueHasExpectedCategories() {
        List<NewsDatabaseHelper.Source> catalogue = NewsDatabaseHelper.defaultCatalogue();
        boolean hasBangladesh = false;
        boolean hasBusiness = false;
        boolean hasTechnology = false;
        boolean hasEconomy = false;
        boolean hasWorld = false;
        boolean hasMarkets = false;
        for (NewsDatabaseHelper.Source source : catalogue) {
            switch (source.category) {
                case "bangladesh": hasBangladesh = true; break;
                case "business": hasBusiness = true; break;
                case "technology": hasTechnology = true; break;
                case "economy": hasEconomy = true; break;
                case "world": hasWorld = true; break;
                case "markets": hasMarkets = true; break;
            }
        }
        assertTrue("bangladesh category missing", hasBangladesh);
        assertTrue("business category missing", hasBusiness);
        assertTrue("technology category missing", hasTechnology);
        assertTrue("economy category missing", hasEconomy);
        assertTrue("world category missing", hasWorld);
        assertTrue("markets category missing", hasMarkets);
    }
}
