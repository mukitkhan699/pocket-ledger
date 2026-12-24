package com.zunari.pocketledger.database;

import android.content.Context;

public final class DatabaseTestSupport {

    private DatabaseTestSupport() {
    }

    public static DatabaseHelper openIsolated(Context context, String databaseName) {
        return new DatabaseHelper(context, databaseName);
    }
}
