package com.zunari.pocketledger.backup;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.zunari.pocketledger.database.DatabaseHelper;
import com.zunari.pocketledger.utils.Constants;
import com.zunari.pocketledger.utils.DateUtils;
import com.zunari.pocketledger.utils.Ids;
import com.zunari.pocketledger.utils.Money;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BackupManager {

    public static final int FORMAT_VERSION = 1;
    public static final int MAX_BACKUP_BYTES = 10 * 1024 * 1024;

    private static final List<String> EXPORT_TABLES = Arrays.asList(
            Constants.TABLE_PROFILES,
            Constants.TABLE_CATEGORIES,
            Constants.TABLE_TRANSACTIONS,
            Constants.TABLE_LOANS,
            Constants.TABLE_LOAN_REPAYMENTS,
            Constants.TABLE_USER_SETTINGS);

    private static final List<String> RESTORE_TABLES = Arrays.asList(
            Constants.TABLE_PROFILES,
            Constants.TABLE_CATEGORIES,
            Constants.TABLE_USER_SETTINGS,
            Constants.TABLE_TRANSACTIONS,
            Constants.TABLE_LOANS,
            Constants.TABLE_LOAN_REPAYMENTS);

    private BackupManager() {
    }

    public static String exportJson(Context context, String userId) throws Exception {
        return exportJson(DatabaseHelper.get(context).getReadableDatabase(), userId);
    }

    static String exportJson(SQLiteDatabase db, String userId) throws Exception {
        return exportJson(db, userId, null);
    }

    static String exportJson(
            SQLiteDatabase db, String userId, Runnable afterCategoriesRead) throws Exception {
        JSONObject root = new JSONObject();
        root.put("app", "Pocket Ledger");
        root.put("format", FORMAT_VERSION);
        root.put("exported_at", DateUtils.nowIso());
        root.put("user_id", userId);
        JSONObject tables = new JSONObject();
        db.beginTransactionNonExclusive();
        try {
            for (String table : EXPORT_TABLES) {
                JSONArray rows = new JSONArray();
                String sql = "SELECT * FROM " + table + " WHERE user_id=? AND deleted=0";
                String[] args = new String[]{userId};
                if (Constants.TABLE_CATEGORIES.equals(table)) {
                    sql = "SELECT * FROM categories WHERE user_id=? AND (deleted=0 OR id IN (" +
                            "SELECT category_id FROM transactions " +
                            "WHERE user_id=? AND deleted=0 AND category_id IS NOT NULL))";
                    args = new String[]{userId, userId};
                }
                try (Cursor cursor = db.rawQuery(sql, args)) {
                    while (cursor.moveToNext()) {
                        rows.put(rowToJson(cursor));
                    }
                }
                tables.put(table, rows);
                if (Constants.TABLE_CATEGORIES.equals(table) && afterCategoriesRead != null) {
                    afterCategoriesRead.run();
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        root.put("tables", tables);
        String json = root.toString(2);
        validateBackupSize(json);
        return json;
    }

    public static String exportTransactionsCsv(Context context, String userId) {
        SQLiteDatabase db = DatabaseHelper.get(context).getReadableDatabase();
        StringBuilder builder = new StringBuilder();
        builder.append("id,occurred_at,date_local,type,category,description,notes,amount_bdt\n");
        String sql = "SELECT t.id, t.occurred_at, t.type, t.description, t.notes, t.amount_minor, " +
                "c.name AS category_name " +
                "FROM transactions t LEFT JOIN categories c ON c.id=t.category_id " +
                "WHERE t.user_id=? AND t.deleted=0 ORDER BY t.occurred_at DESC";
        try (Cursor c = db.rawQuery(sql, new String[]{userId})) {
            while (c.moveToNext()) {
                builder.append(csv(c.getString(0))).append(',');
                builder.append(csv(c.getString(1))).append(',');
                builder.append(csv(DateUtils.localDate(c.getString(1)))).append(',');
                builder.append(csv(c.getString(2))).append(',');
                builder.append(csv(c.getString(6))).append(',');
                builder.append(csv(c.getString(3))).append(',');
                builder.append(csv(c.getString(4))).append(',');
                builder.append(Money.decimal(c.getLong(5)));
                builder.append('\n');
            }
        }
        return builder.toString();
    }

    public static int restoreJson(Context context, String userId, String json) throws Exception {
        SQLiteDatabase db = DatabaseHelper.get(context).getWritableDatabase();
        return restoreJson(db, userId, json);
    }

    static int restoreJson(SQLiteDatabase db, String userId, String json) throws Exception {
        validateBackupSize(json);
        JSONObject root = new JSONObject(json);
        validateBackupFormat(root);
        JSONObject tables = root.optJSONObject("tables");
        if (tables == null) {
            throw new IllegalArgumentException("Backup file is missing its data tables.");
        }
        validateBackupStructure(tables);
        Map<String, Set<String>> columns = new HashMap<>();
        String now = DateUtils.nowIso();
        int imported = 0;
        db.beginTransaction();
        try {
            validateBackupRelationships(db, userId, tables);
            for (String table : RESTORE_TABLES) {
                JSONArray rows = tables.getJSONArray(table);
                Set<String> tableColumns = columns.get(table);
                if (tableColumns == null) {
                    tableColumns = tableColumns(db, table);
                    columns.put(table, tableColumns);
                }
                if (tableColumns.isEmpty()) {
                    throw new IllegalStateException("Backup table is not available: " + table);
                }
                boolean singleton = Constants.TABLE_PROFILES.equals(table)
                        || Constants.TABLE_USER_SETTINGS.equals(table);
                for (int i = 0; i < rows.length(); i++) {
                    JSONObject row = rows.getJSONObject(i);
                    ContentValues values = new ContentValues();
                    Iterator<String> keys = row.keys();
                    while (keys.hasNext()) {
                        String key = keys.next();
                        if (!tableColumns.contains(key)) {
                            continue;
                        }
                        Object value = row.get(key);
                        if (value == null || value == JSONObject.NULL) {
                            values.putNull(key);
                        } else if (value instanceof Boolean) {
                            values.put(key, (Boolean) value ? 1 : 0);
                        } else if (value instanceof Number) {
                            values.put(key, ((Number) value).longValue());
                        } else {
                            values.put(key, String.valueOf(value));
                        }
                    }
                    if (tableColumns.contains("user_id")) {
                        values.put("user_id", userId);
                    }
                    if (Constants.TABLE_PROFILES.equals(table)) {
                        values.put("id", userId);
                    }
                    if (tableColumns.contains("created_at") && !values.containsKey("created_at")) {
                        values.put("created_at", now);
                    }
                    if (tableColumns.contains("updated_at") && !values.containsKey("updated_at")) {
                        values.put("updated_at", now);
                    }
                    String keyValue = singleton ? userId : values.getAsString("id");
                    if (keyValue == null || keyValue.isEmpty()) {
                        throw new IllegalArgumentException(
                                "Backup row is missing its id in table " + table + ".");
                    }
                    if (singleton && !values.containsKey("id")
                            && Constants.TABLE_USER_SETTINGS.equals(table)) {
                        values.put("id", Ids.deterministic(
                                "user-settings:" + userId));
                    }
                    String where = singleton ? "user_id=?" : "user_id=? AND id=?";
                    String[] whereArgs = singleton
                            ? new String[]{userId}
                            : new String[]{userId, keyValue};
                    int updated = db.update(table, values, where, whereArgs);
                    if (updated == 0) {
                        db.insertOrThrow(table, null, values);
                    }
                    imported++;
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return imported;
    }

    private static void validateBackupRelationships(
            SQLiteDatabase db, String userId, JSONObject tables) throws Exception {
        JSONArray categories = tables.getJSONArray(Constants.TABLE_CATEGORIES);
        JSONArray loans = tables.getJSONArray(Constants.TABLE_LOANS);
        Set<String> categoryIds = backupIds(categories);
        Set<String> loanIds = backupIds(loans);
        Set<String> referencedCategories = new HashSet<>();
        Set<String> referencedLoans = new HashSet<>();

        JSONArray transactions = tables.getJSONArray(Constants.TABLE_TRANSACTIONS);
        for (int i = 0; i < transactions.length(); i++) {
            JSONObject transaction = transactions.getJSONObject(i);
            String categoryId = optionalReferenceId(
                    transaction, "category_id", Constants.TABLE_TRANSACTIONS);
            if (categoryId == null && !transaction.has("category_id")) {
                categoryId = existingTransactionCategory(db, userId,
                        transaction.getString("id"));
            }
            if (categoryId != null) {
                referencedCategories.add(categoryId);
            }
        }

        JSONArray repayments = tables.getJSONArray(Constants.TABLE_LOAN_REPAYMENTS);
        for (int i = 0; i < repayments.length(); i++) {
            referencedLoans.add(requiredReferenceId(
                    repayments.getJSONObject(i), "loan_id", Constants.TABLE_LOAN_REPAYMENTS));
        }

        validateParentOwnership(db, Constants.TABLE_CATEGORIES, userId,
                categoryIds, referencedCategories);
        validateParentOwnership(db, Constants.TABLE_LOANS, userId, loanIds, referencedLoans);
    }

    private static Set<String> backupIds(JSONArray rows) throws Exception {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < rows.length(); i++) {
            ids.add(rows.getJSONObject(i).getString("id"));
        }
        return ids;
    }

    private static void validateParentOwnership(
            SQLiteDatabase db, String table, String userId, Set<String> backupIds,
            Set<String> referencedIds) {
        for (String id : referencedIds) {
            String owner = null;
            try (Cursor cursor = db.rawQuery(
                    "SELECT user_id FROM " + table + " WHERE id=?", new String[]{id})) {
                if (cursor.moveToFirst()) {
                    owner = cursor.getString(0);
                }
            }
            if (owner != null && !userId.equals(owner)) {
                throw new IllegalArgumentException(
                        "Backup references a " + table + " record owned by another profile.");
            }
            if (owner == null && !backupIds.contains(id)) {
                throw new IllegalArgumentException(
                        "Backup references a missing " + table + " record.");
            }
        }
    }

    private static String optionalReferenceId(JSONObject row, String field, String table) {
        Object value = row.opt(field);
        if (value == null || value == JSONObject.NULL) {
            return null;
        }
        if (!(value instanceof String) || ((String) value).isEmpty()) {
            throw invalidReference(table, field);
        }
        return (String) value;
    }

    private static String requiredReferenceId(JSONObject row, String field, String table) {
        String id = optionalReferenceId(row, field, table);
        if (id == null) {
            throw invalidReference(table, field);
        }
        return id;
    }

    private static IllegalArgumentException invalidReference(String table, String field) {
        return new IllegalArgumentException(
                "Backup row has a missing or invalid " + field + " in " + table + ".");
    }

    private static String existingTransactionCategory(
            SQLiteDatabase db, String userId, String transactionId) {
        try (Cursor cursor = db.rawQuery(
                "SELECT category_id FROM transactions WHERE user_id=? AND id=?",
                new String[]{userId, transactionId})) {
            if (cursor.moveToFirst()) {
                return cursor.isNull(0) ? null : cursor.getString(0);
            }
        }
        return null;
    }

    private static void validateBackupFormat(JSONObject root) {
        if (!root.has("format")) {
            return;
        }
        Object format = root.opt("format");
        if (!(format instanceof Number)
                || ((Number) format).doubleValue() != FORMAT_VERSION) {
            throw new IllegalArgumentException("Unsupported backup format version.");
        }
    }

    static void validateBackupSize(String json) {
        if (json == null
                || json.getBytes(StandardCharsets.UTF_8).length > MAX_BACKUP_BYTES) {
            throw new IllegalArgumentException("Backup file exceeds the 10 MiB size limit.");
        }
    }

    private static void validateBackupStructure(JSONObject tables) {
        for (String table : RESTORE_TABLES) {
            JSONArray rows = tables.optJSONArray(table);
            if (rows == null) {
                throw new IllegalArgumentException(
                        "Backup is missing the " + table + " table data.");
            }
            boolean singleton = Constants.TABLE_PROFILES.equals(table)
                    || Constants.TABLE_USER_SETTINGS.equals(table);
            if (singleton && rows.length() > 1) {
                throw new IllegalArgumentException(
                        "Backup contains more than one row for " + table + ".");
            }
            Set<String> ids = new HashSet<>();
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.optJSONObject(i);
                if (row == null) {
                    throw new IllegalArgumentException(
                            "Backup contains an invalid row in " + table + ".");
                }
                validateFinancialDate(table, row);
                if (singleton) {
                    continue;
                }
                String id = row.optString("id", "");
                if (id.isEmpty() || !ids.add(id)) {
                    throw new IllegalArgumentException(
                            "Backup contains a missing or duplicate id in " + table + ".");
                }
            }
        }
    }

    private static void validateFinancialDate(String table, JSONObject row) {
        if (row.has("created_at")) {
            requireInstant(row, "created_at", table);
        }
        if (row.has("updated_at")) {
            requireInstant(row, "updated_at", table);
        }
        if (Constants.TABLE_TRANSACTIONS.equals(table)) {
            requireInstant(row, "occurred_at", table);
        } else if (Constants.TABLE_LOANS.equals(table)) {
            requireDate(row, "loan_date", table);
        } else if (Constants.TABLE_LOAN_REPAYMENTS.equals(table)) {
            requireDate(row, "repayment_date", table);
        }
    }

    private static void requireDate(JSONObject row, String field, String table) {
        String value = requiredDateString(row, field, table);
        try {
            LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw invalidDate(table, field, e);
        }
    }

    private static void requireInstant(JSONObject row, String field, String table) {
        String value = requiredDateString(row, field, table);
        try {
            Instant.parse(value);
        } catch (DateTimeParseException e) {
            try {
                ZonedDateTime.parse(value);
            } catch (DateTimeParseException invalid) {
                throw invalidDate(table, field, invalid);
            }
        }
    }

    private static String requiredDateString(JSONObject row, String field, String table) {
        Object value = row.opt(field);
        if (!(value instanceof String) || ((String) value).trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Backup row has a missing or invalid " + field + " in " + table + ".");
        }
        return (String) value;
    }

    private static IllegalArgumentException invalidDate(
            String table, String field, DateTimeParseException cause) {
        return new IllegalArgumentException(
                "Backup row has an invalid " + field + " in " + table + ".", cause);
    }

    private static JSONObject rowToJson(Cursor cursor) throws Exception {
        JSONObject object = new JSONObject();
        String[] names = cursor.getColumnNames();
        for (int i = 0; i < names.length; i++) {
            if (cursor.isNull(i)) {
                object.put(names[i], JSONObject.NULL);
                continue;
            }
            switch (cursor.getType(i)) {
                case Cursor.FIELD_TYPE_INTEGER:
                    object.put(names[i], cursor.getLong(i));
                    break;
                case Cursor.FIELD_TYPE_FLOAT:
                    object.put(names[i], cursor.getDouble(i));
                    break;
                case Cursor.FIELD_TYPE_BLOB:
                    object.put(names[i], "");
                    break;
                default:
                    object.put(names[i], cursor.getString(i));
                    break;
            }
        }
        return object;
    }

    private static Set<String> tableColumns(SQLiteDatabase db, String table) {
        Set<String> columns = new HashSet<>();
        try (Cursor c = db.rawQuery("PRAGMA table_info(" + table + ")", null)) {
            int nameIndex = c.getColumnIndex("name");
            while (c.moveToNext()) {
                if (nameIndex >= 0) {
                    columns.add(c.getString(nameIndex));
                }
            }
        }
        return columns;
    }

    private static String csv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
