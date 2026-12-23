package com.zunari.pocketledger.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.zunari.pocketledger.models.UserSettings;
import com.zunari.pocketledger.utils.Constants;
import com.zunari.pocketledger.utils.DateUtils;
import com.zunari.pocketledger.utils.Ids;

public class SettingsDao {

    private final DatabaseHelper helper;

    public SettingsDao(Context context) {
        this.helper = DatabaseHelper.get(context);
    }

    public UserSettings getUserSettings(String userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM user_settings WHERE user_id=? AND deleted=0", new String[]{userId})) {
            if (c.moveToFirst()) {
                return UserSettings.fromCursor(c);
            }
        }
        UserSettings settings = new UserSettings();
        settings.id = Ids.deterministic("user-settings:" + userId);
        settings.userId = userId;
        settings.theme = Constants.THEME_DARK;
        settings.createdAt = DateUtils.nowIso();
        settings.updatedAt = settings.createdAt;
        saveUserSettings(settings);
        return settings;
    }

    public void saveUserSettings(UserSettings settings) {
        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("id", settings.id);
        values.put("user_id", settings.userId);
        values.put("theme", settings.theme);
        values.put("created_at", settings.createdAt);
        values.put("updated_at", settings.updatedAt);
        values.put("deleted", settings.deleted ? 1 : 0);
        db.insertWithOnConflict("user_settings", null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }
}
