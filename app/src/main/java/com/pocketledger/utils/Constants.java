package com.pocketledger.utils;

public final class Constants {

    public static final String DB_NAME = "pocket_ledger.db";
    public static final int DB_VERSION = 2;

    public static final String PREF_FILE = "pocket_ledger_prefs";
    public static final String SECURE_PREF_FILE = "pocket_ledger_secure";

    public static final String TABLE_PROFILES = "profiles";
    public static final String TABLE_TRANSACTIONS = "transactions";
    public static final String TABLE_CATEGORIES = "categories";
    public static final String TABLE_LOANS = "loans";
    public static final String TABLE_LOAN_REPAYMENTS = "loan_repayments";
    public static final String TABLE_USER_SETTINGS = "user_settings";
    public static final String TABLE_SYNC_METADATA = "sync_metadata";

    public static final String TYPE_INCOME = "income";
    public static final String TYPE_EXPENSE = "expense";

    public static final String LOAN_BORROWED = "BORROWED";
    public static final String LOAN_LENT = "LENT";

    public static final String THEME_SYSTEM = "system";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";

    public static final String ACTION_SYNC_STATUS = "com.pocketledger.SYNC_STATUS";
    public static final String ACTION_AUTH_EXPIRED = "com.pocketledger.AUTH_EXPIRED";
    public static final String ACTION_NEWS_UPDATED = "com.pocketledger.NEWS_UPDATED";
    public static final String EXTRA_SYNC_MESSAGE = "sync_message";
    public static final String EXTRA_SYNC_SUCCESS = "sync_success";

    public static final String WORK_SYNC = "pocketledger-sync";
    public static final String WORK_NEWS = "pocketledger-news";
    public static final String WORK_NEWS_NOW = "pocketledger-news-now";

    public static final int REQUEST_EXPORT_JSON = 201;
    public static final int REQUEST_EXPORT_CSV = 202;
    public static final int REQUEST_RESTORE_JSON = 203;

    private Constants() {
    }
}
