package com.zunari.pocketledger.utils;

import android.content.Context;

import com.zunari.pocketledger.database.CategoryDao;
import com.zunari.pocketledger.database.ProfileDao;
import com.zunari.pocketledger.database.SettingsDao;
import com.zunari.pocketledger.models.Profile;
import com.zunari.pocketledger.models.UserSettings;

/**
 * Resolves the single on-device local profile. It reuses an existing profile
 * when a database already contains one so upgraded or imported financial data
 * stays accessible, and creates a deterministic local profile on first launch.
 */
public final class LocalAccount {

    private static final Object LOCK = new Object();

    private LocalAccount() {
    }

    public static Profile ensure(Context context) {
        Context app = context.getApplicationContext();
        synchronized (LOCK) {
            ProfileDao profileDao = new ProfileDao(app);
            Profile profile = profileDao.findAnyActive();
            if (profile == null) {
                String now = DateUtils.nowIso();
                profile = new Profile();
                profile.id = Constants.LOCAL_USER_ID;
                profile.userId = Constants.LOCAL_USER_ID;
                profile.email = null;
                profile.fullName = Constants.LOCAL_DISPLAY_NAME;
                profile.createdAt = now;
                profile.updatedAt = now;
                profile.deleted = false;
                profileDao.upsert(profile);
            }
            new CategoryDao(app).seedDefaults(profile.userId);
            UserSettings settings = new SettingsDao(app).getUserSettings(profile.userId);
            Prefs.setTheme(app, settings.theme);
            return profile;
        }
    }

    public static String userId(Context context) {
        return ensure(context).userId;
    }

    public static String displayName(Context context) {
        Profile profile = ensure(context);
        if (profile.fullName == null || profile.fullName.trim().isEmpty()) {
            return Constants.LOCAL_DISPLAY_NAME;
        }
        return profile.fullName.trim();
    }
}
