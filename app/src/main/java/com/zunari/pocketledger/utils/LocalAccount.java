package com.zunari.pocketledger.utils;

import android.content.Context;

import com.zunari.pocketledger.database.CategoryDao;
import com.zunari.pocketledger.database.ProfileDao;
import com.zunari.pocketledger.database.SettingsDao;
import com.zunari.pocketledger.models.Profile;
import com.zunari.pocketledger.models.UserSettings;

import java.util.List;

/**
 * Resolves the selected on-device profile. Existing profiles remain available
 * for selection, and a deterministic local profile is created on first launch.
 */
public final class LocalAccount {

    private static final Object LOCK = new Object();

    private LocalAccount() {
    }

    public static Profile ensure(Context context) {
        Context app = context.getApplicationContext();
        synchronized (LOCK) {
            ProfileDao profileDao = new ProfileDao(app);
            List<Profile> profiles = profileDao.findAllActive();
            Profile profile = selectActiveProfile(
                    profiles, Prefs.getActiveProfileUserId(app));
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
            Prefs.setActiveProfileUserId(app, profile.userId);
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

    static Profile selectActiveProfile(List<Profile> profiles, String selectedUserId) {
        if (selectedUserId != null) {
            for (Profile profile : profiles) {
                if (selectedUserId.equals(profile.userId)) {
                    return profile;
                }
            }
        }
        return profiles.isEmpty() ? null : profiles.get(0);
    }
}
