package com.pocketledger;

import android.app.Application;

import com.pocketledger.utils.ThemeUtils;
import com.pocketledger.workers.NewsScheduler;
import com.pocketledger.workers.WorkerScheduler;

public class PocketLedgerApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ThemeUtils.applySavedTheme(this);
        WorkerScheduler.scheduleAll(this);
        NewsScheduler.scheduleNews(this);
    }
}
