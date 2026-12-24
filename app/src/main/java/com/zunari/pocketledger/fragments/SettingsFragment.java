package com.zunari.pocketledger.fragments;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.zunari.pocketledger.BuildConfig;
import com.zunari.pocketledger.R;
import com.zunari.pocketledger.activities.BackupActivity;
import com.zunari.pocketledger.database.ProfileDao;
import com.zunari.pocketledger.database.SettingsDao;
import com.zunari.pocketledger.models.Profile;
import com.zunari.pocketledger.models.UserSettings;
import com.zunari.pocketledger.utils.AppExecutors;
import com.zunari.pocketledger.utils.Constants;
import com.zunari.pocketledger.utils.DateUtils;
import com.zunari.pocketledger.utils.LocalAccount;
import com.zunari.pocketledger.utils.Prefs;
import com.zunari.pocketledger.utils.ThemeUtils;

import java.util.ArrayList;
import java.util.List;

public class SettingsFragment extends Fragment {

    private TextView themeValue;
    private TextView versionValue;
    private View profileRow;
    private TextView profileValue;
    private List<Profile> profiles = new ArrayList<>();
    private String activeUserId;
    private UserSettings settings;
    private boolean binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_settings, container, false);
        themeValue = view.findViewById(R.id.themeValue);
        versionValue = view.findViewById(R.id.versionValue);
        profileRow = view.findViewById(R.id.profileRow);
        profileValue = view.findViewById(R.id.profileValue);

        versionValue.setText(BuildConfig.VERSION_NAME);

        view.findViewById(R.id.themeRow).setOnClickListener(v -> chooseTheme());
        profileRow.setOnClickListener(v -> chooseProfile());
        view.findViewById(R.id.backupRow).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), BackupActivity.class)));

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        final String userId = LocalAccount.userId(requireContext());
        activeUserId = userId;
        final Context appContext = requireContext().getApplicationContext();
        AppExecutors.io().execute(() -> {
            SettingsDao dao = new SettingsDao(appContext);
            UserSettings loaded = dao.getUserSettings(userId);
            List<Profile> loadedProfiles = new ProfileDao(appContext).findAllActive();
            AppExecutors.main(() -> {
                if (!isAdded()) return;
                settings = loaded;
                profiles = loadedProfiles;
                binding = true;
                themeValue.setText(ThemeUtils.label(requireContext(), loaded.theme));
                profileRow.setVisibility(profiles.size() > 1 ? View.VISIBLE : View.GONE);
                Profile activeProfile = findProfile(activeUserId);
                if (activeProfile != null) {
                    profileValue.setText(profileLabel(activeProfile));
                }
                binding = false;
            });
        });
    }

    private void saveSettings() {
        if (settings == null) return;
        settings.updatedAt = DateUtils.nowIso();
        final Context appContext = requireContext().getApplicationContext();
        AppExecutors.io().execute(() -> {
            new SettingsDao(appContext).saveUserSettings(settings);
        });
    }

    private void chooseTheme() {
        if (settings == null) return;
        String[] labels = {getString(R.string.theme_dark), getString(R.string.theme_light), getString(R.string.theme_system)};
        String[] values = {Constants.THEME_DARK, Constants.THEME_LIGHT, Constants.THEME_SYSTEM};
        int selected = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(settings.theme)) selected = i;
        }
        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle(R.string.theme)
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    String theme = values[which];
                    Prefs.setTheme(requireContext(), theme);
                    settings.theme = theme;
                    saveSettings();
                    ThemeUtils.applyTheme(theme);
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void chooseProfile() {
        if (profiles.size() < 2) return;
        String[] labels = new String[profiles.size()];
        int selected = 0;
        for (int i = 0; i < profiles.size(); i++) {
            Profile profile = profiles.get(i);
            labels[i] = profileLabel(profile);
            if (profile.userId.equals(activeUserId)) {
                selected = i;
            }
        }
        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle(R.string.choose_local_profile)
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    String userId = profiles.get(which).userId;
                    dialog.dismiss();
                    Context appContext = requireContext().getApplicationContext();
                    AppExecutors.io().execute(() -> {
                        Prefs.setActiveProfileUserId(appContext, userId);
                        LocalAccount.ensure(appContext);
                        String theme = Prefs.getTheme(appContext);
                        AppExecutors.main(() -> {
                            if (!isAdded()) return;
                            ThemeUtils.applyTheme(theme);
                            requireActivity().recreate();
                        });
                    });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private Profile findProfile(String userId) {
        for (Profile profile : profiles) {
            if (profile.userId.equals(userId)) {
                return profile;
            }
        }
        return null;
    }

    private String profileLabel(Profile profile) {
        String name = profile.fullName == null ? "" : profile.fullName.trim();
        String email = profile.email == null ? "" : profile.email.trim();
        if (!name.isEmpty() && !email.isEmpty()) {
            return name + " (" + email + ")";
        }
        if (!name.isEmpty()) {
            return name + " (" + profile.userId + ")";
        }
        return email.isEmpty() ? profile.userId : email;
    }

}
