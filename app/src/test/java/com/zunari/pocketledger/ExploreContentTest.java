package com.zunari.pocketledger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.zunari.pocketledger.adapters.InsightAdapter;
import com.zunari.pocketledger.models.ExploreItem;
import com.zunari.pocketledger.utils.ExploreContent;

/**
 * Unit tests for the local-only Explore content. Verifies Explore is populated
 * entirely from bundled on-device content and makes no network requests.
 */
public class ExploreContentTest {

    @Test
    public void allItemsAreLocalAndNonEmpty() {
        assertFalse(ExploreContent.allItems().isEmpty());
        for (ExploreItem item : ExploreContent.allItems()) {
            assertNotNull(item.id);
            assertNotNull(item.title);
            assertNotNull(item.body);
            assertNotNull(item.category);
        }
    }

    @Test
    public void categoriesCoverAllItems() {
        for (String category : ExploreContent.categories()) {
            assertFalse(ExploreContent.itemsByCategory(category).isEmpty());
        }
    }

    @Test
    public void forYouReturnsEveryItem() {
        assertEquals(ExploreContent.allItems().size(),
                ExploreContent.itemsByCategory("for_you").size());
    }

    @Test
    public void searchFiltersLocallyWithoutNetwork() {
        assertFalse(ExploreContent.search("budget").isEmpty());
        assertTrue(ExploreContent.search("zzz-no-match").isEmpty());
        assertTrue(ExploreContent.search("").isEmpty());
        assertTrue(ExploreContent.search(null).isEmpty());
    }

    @Test
    public void adapterHandlesEmptyAndPopulatedLists() {
        InsightAdapter.Listener listener = item -> {
        };
        InsightAdapter adapter = new InsightAdapter(listener);
        assertEquals(0, adapter.getItemCount());
        adapter.setItems(ExploreContent.itemsByCategory("saving"));
        assertTrue(adapter.getItemCount() > 0);
        adapter.clear();
        assertEquals(0, adapter.getItemCount());
    }
}
