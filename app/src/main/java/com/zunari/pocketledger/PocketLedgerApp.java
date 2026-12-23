package com.zunari.pocketledger;

import android.app.Application;

import com.zunari.pocketledger.utils.ThemeUtils;

public class PocketLedgerApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ThemeUtils.applySavedTheme(this);
    }
}
