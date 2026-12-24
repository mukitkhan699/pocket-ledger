package com.zunari.pocketledger.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.zunari.pocketledger.utils.Constants;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static volatile DatabaseHelper instance;

    public static DatabaseHelper get(Context context) {
        if (instance == null) {
            synchronized (DatabaseHelper.class) {
                if (instance == null) {
                    instance = new DatabaseHelper(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private DatabaseHelper(Context context) {
        this(context, Constants.DB_NAME);
    }

    DatabaseHelper(Context context, String databaseName) {
        super(context, databaseName, null, Constants.DB_VERSION);
        setWriteAheadLoggingEnabled(true);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE profiles (" +
                "id TEXT PRIMARY KEY," +
                "user_id TEXT NOT NULL UNIQUE," +
                "email TEXT," +
                "full_name TEXT," +
                "created_at TEXT NOT NULL," +
                "updated_at TEXT NOT NULL," +
                "deleted INTEGER NOT NULL DEFAULT 0" +
                ")");

        db.execSQL("CREATE TABLE categories (" +
                "id TEXT PRIMARY KEY," +
                "user_id TEXT NOT NULL," +
                "name TEXT NOT NULL," +
                "type TEXT NOT NULL CHECK(type IN ('income','expense'))," +
                "icon TEXT," +
                "color TEXT," +
                "is_default INTEGER NOT NULL DEFAULT 0," +
                "is_food INTEGER NOT NULL DEFAULT 0," +
                "created_at TEXT NOT NULL," +
                "updated_at TEXT NOT NULL," +
                "deleted INTEGER NOT NULL DEFAULT 0," +
                "FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE" +
                ")");
        db.execSQL("CREATE UNIQUE INDEX ux_categories_user_name ON categories(user_id, name) WHERE deleted = 0");
        db.execSQL("CREATE INDEX ix_categories_user_type ON categories(user_id, type, deleted)");

        db.execSQL("CREATE TABLE transactions (" +
                "id TEXT PRIMARY KEY," +
                "user_id TEXT NOT NULL," +
                "type TEXT NOT NULL CHECK(type IN ('income','expense'))," +
                "category_id TEXT," +
                "description TEXT," +
                "notes TEXT," +
                "amount_minor INTEGER NOT NULL CHECK(amount_minor > 0)," +
                "occurred_at TEXT NOT NULL," +
                "created_at TEXT NOT NULL," +
                "updated_at TEXT NOT NULL," +
                "deleted INTEGER NOT NULL DEFAULT 0," +
                "FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE," +
                "FOREIGN KEY(category_id) REFERENCES categories(id) ON DELETE SET NULL" +
                ")");
        db.execSQL("CREATE INDEX ix_tx_user_date ON transactions(user_id, occurred_at, deleted)");
        db.execSQL("CREATE INDEX ix_tx_user_type ON transactions(user_id, type, deleted)");
        db.execSQL("CREATE INDEX ix_tx_category ON transactions(user_id, category_id, deleted)");
        db.execSQL("CREATE TABLE loans (" +
                "id TEXT PRIMARY KEY," +
                "user_id TEXT NOT NULL," +
                "direction TEXT NOT NULL CHECK(direction IN ('BORROWED','LENT'))," +
                "person_name TEXT NOT NULL," +
                "principal_minor INTEGER NOT NULL CHECK(principal_minor > 0)," +
                "loan_date TEXT NOT NULL," +
                "description TEXT," +
                "created_at TEXT NOT NULL," +
                "updated_at TEXT NOT NULL," +
                "deleted INTEGER NOT NULL DEFAULT 0," +
                "FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE" +
                ")");
        db.execSQL("CREATE INDEX ix_loans_user ON loans(user_id, direction, deleted)");

        db.execSQL("CREATE TABLE loan_repayments (" +
                "id TEXT PRIMARY KEY," +
                "user_id TEXT NOT NULL," +
                "loan_id TEXT NOT NULL," +
                "amount_minor INTEGER NOT NULL CHECK(amount_minor > 0)," +
                "repayment_date TEXT NOT NULL," +
                "notes TEXT," +
                "created_at TEXT NOT NULL," +
                "updated_at TEXT NOT NULL," +
                "deleted INTEGER NOT NULL DEFAULT 0," +
                "FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE," +
                "FOREIGN KEY(loan_id) REFERENCES loans(id) ON DELETE CASCADE" +
                ")");
        db.execSQL("CREATE INDEX ix_repayments_loan ON loan_repayments(loan_id, deleted)");
        db.execSQL("CREATE INDEX ix_repayments_user ON loan_repayments(user_id, repayment_date, deleted)");

        db.execSQL("CREATE TABLE user_settings (" +
                "id TEXT PRIMARY KEY," +
                "user_id TEXT NOT NULL UNIQUE," +
                "theme TEXT NOT NULL DEFAULT 'dark'," +
                "created_at TEXT NOT NULL," +
                "updated_at TEXT NOT NULL," +
                "deleted INTEGER NOT NULL DEFAULT 0," +
                "FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE" +
                ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            migrateToVersion2(db);
        }
        if (oldVersion < 3) {
            migrateToVersion3(db);
        }
    }

    /**
     * Version 2 removes the Hostel Meals feature. Existing financial records,
     * categories, loans, profiles, and user settings are preserved. The meal
     * tables and the meal link column are dropped; old linked transactions stay
     * as ordinary transactions.
     *
     * SQLite on API 26-34 does not support reliable DROP COLUMN with foreign
     * keys, so tables are rebuilt instead of using ALTER TABLE ... DROP COLUMN.
     * SQLiteOpenHelper runs this method inside its own transaction.
     */
    private void migrateToVersion2(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE transactions_new (" +
                "id TEXT PRIMARY KEY," +
                "user_id TEXT NOT NULL," +
                "type TEXT NOT NULL CHECK(type IN ('income','expense'))," +
                "category_id TEXT," +
                "description TEXT," +
                "notes TEXT," +
                "amount_minor INTEGER NOT NULL CHECK(amount_minor > 0)," +
                "occurred_at TEXT NOT NULL," +
                "created_at TEXT NOT NULL," +
                "updated_at TEXT NOT NULL," +
                "deleted INTEGER NOT NULL DEFAULT 0," +
                "FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE," +
                "FOREIGN KEY(category_id) REFERENCES categories(id) ON DELETE SET NULL" +
                ")");
        db.execSQL("INSERT INTO transactions_new " +
                "(id, user_id, type, category_id, description, notes, amount_minor, " +
                "occurred_at, created_at, updated_at, deleted) " +
                "SELECT id, user_id, type, category_id, description, notes, amount_minor, " +
                "occurred_at, created_at, updated_at, deleted FROM transactions");
        db.execSQL("DROP TABLE transactions");
        db.execSQL("ALTER TABLE transactions_new RENAME TO transactions");
        db.execSQL("CREATE INDEX ix_tx_user_date ON transactions(user_id, occurred_at, deleted)");
        db.execSQL("CREATE INDEX ix_tx_user_type ON transactions(user_id, type, deleted)");
        db.execSQL("CREATE INDEX ix_tx_category ON transactions(user_id, category_id, deleted)");

        db.execSQL("DROP TABLE IF EXISTS meal_entries");
        db.execSQL("DROP TABLE IF EXISTS meal_settings");

        db.execSQL("CREATE TABLE user_settings_new (" +
                "id TEXT PRIMARY KEY," +
                "user_id TEXT NOT NULL UNIQUE," +
                "theme TEXT NOT NULL DEFAULT 'dark'," +
                "auto_sync_enabled INTEGER NOT NULL DEFAULT 1," +
                "last_sync_at TEXT," +
                "created_at TEXT NOT NULL," +
                "updated_at TEXT NOT NULL," +
                "deleted INTEGER NOT NULL DEFAULT 0," +
                "FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE" +
                ")");
        db.execSQL("INSERT INTO user_settings_new " +
                "(id, user_id, theme, auto_sync_enabled, last_sync_at, created_at, updated_at, deleted) " +
                "SELECT id, user_id, theme, auto_sync_enabled, last_sync_at, created_at, updated_at, deleted " +
                "FROM user_settings");
        db.execSQL("DROP TABLE user_settings");
        db.execSQL("ALTER TABLE user_settings_new RENAME TO user_settings");

        db.execSQL("DELETE FROM sync_queue WHERE table_name IN ('meal_settings','meal_entries')");
        db.execSQL("DELETE FROM sync_metadata WHERE table_name IN ('meal_settings','meal_entries')");
        db.execSQL("DELETE FROM sync_conflicts WHERE table_name IN ('meal_settings','meal_entries')");
    }

    /**
     * Version 3 makes Pocket Ledger local-only: cloud sync tables are removed
     * and user_settings keeps only the local theme setting. Financial records,
     * categories, loans, repayments, profiles and the selected theme are copied
     * forward without deleting any financial data.
     */
    private void migrateToVersion3(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE user_settings_new (" +
                "id TEXT PRIMARY KEY," +
                "user_id TEXT NOT NULL UNIQUE," +
                "theme TEXT NOT NULL DEFAULT 'dark'," +
                "created_at TEXT NOT NULL," +
                "updated_at TEXT NOT NULL," +
                "deleted INTEGER NOT NULL DEFAULT 0," +
                "FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE" +
                ")");
        db.execSQL("INSERT INTO user_settings_new " +
                "(id, user_id, theme, created_at, updated_at, deleted) " +
                "SELECT id, user_id, theme, created_at, updated_at, deleted FROM user_settings");
        db.execSQL("DROP TABLE user_settings");
        db.execSQL("ALTER TABLE user_settings_new RENAME TO user_settings");
        db.execSQL("DROP TABLE IF EXISTS sync_queue");
        db.execSQL("DROP TABLE IF EXISTS sync_conflicts");
        db.execSQL("DROP TABLE IF EXISTS sync_metadata");
    }
}
