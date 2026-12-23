package com.zunari.pocketledger;

import android.app.Application;

import com.zunari.pocketledger.utils.ThemeUtils;
import com.zunari.pocketledger.workers.NewsScheduler;

public class PocketLedgerApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ThemeUtils.applySavedTheme(this);
        // Schedule periodic news refresh (every 6h, network-constrained).
        // No articles are fetched until the user enables at least one publisher.
        NewsScheduler.scheduleNews(this);
    }
}
