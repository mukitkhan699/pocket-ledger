package com.zunari.pocketledger.models;

import android.database.Cursor;

import com.zunari.pocketledger.utils.Constants;

public class UserSettings {
    public String id;
    public String userId;
    public String theme = Constants.THEME_DARK;
    public String createdAt;
    public String updatedAt;
    public boolean deleted;

    public UserSettings() {
    }

    public static UserSettings fromCursor(Cursor c) {
        UserSettings settings = new UserSettings();
        settings.id = c.getString(c.getColumnIndexOrThrow("id"));
        settings.userId = c.getString(c.getColumnIndexOrThrow("user_id"));
        settings.theme = c.getString(c.getColumnIndexOrThrow("theme"));
        settings.createdAt = c.getString(c.getColumnIndexOrThrow("created_at"));
        settings.updatedAt = c.getString(c.getColumnIndexOrThrow("updated_at"));
        settings.deleted = c.getInt(c.getColumnIndexOrThrow("deleted")) == 1;
        return settings;
    }
}
