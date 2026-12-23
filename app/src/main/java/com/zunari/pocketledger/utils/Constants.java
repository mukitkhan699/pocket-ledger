package com.zunari.pocketledger.utils;

public final class Constants {

    public static final String DB_NAME = "pocket_ledger.db";
    public static final int DB_VERSION = 3;

    public static final String PREF_FILE = "pocket_ledger_prefs";

    public static final String LOCAL_USER_ID = "local-user";
    public static final String LOCAL_DISPLAY_NAME = "Friend";

    public static final String TABLE_PROFILES = "profiles";
    public static final String TABLE_TRANSACTIONS = "transactions";
    public static final String TABLE_CATEGORIES = "categories";
    public static final String TABLE_LOANS = "loans";
    public static final String TABLE_LOAN_REPAYMENTS = "loan_repayments";
    public static final String TABLE_USER_SETTINGS = "user_settings";

    public static final String TYPE_INCOME = "income";
    public static final String TYPE_EXPENSE = "expense";

    public static final String LOAN_BORROWED = "BORROWED";
    public static final String LOAN_LENT = "LENT";

    public static final String THEME_SYSTEM = "system";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";

    public static final int REQUEST_EXPORT_JSON = 201;
    public static final int REQUEST_EXPORT_CSV = 202;
    public static final int REQUEST_RESTORE_JSON = 203;

    private Constants() {
    }
}
