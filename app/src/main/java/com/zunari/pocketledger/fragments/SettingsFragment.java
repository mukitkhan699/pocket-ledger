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
import com.zunari.pocketledger.database.SettingsDao;
import com.zunari.pocketledger.models.UserSettings;
import com.zunari.pocketledger.utils.AppExecutors;
import com.zunari.pocketledger.utils.Constants;
import com.zunari.pocketledger.utils.DateUtils;
import com.zunari.pocketledger.utils.LocalAccount;
import com.zunari.pocketledger.utils.Prefs;
import com.zunari.pocketledger.utils.ThemeUtils;

public class SettingsFragment extends Fragment {

    private TextView themeValue;
    private TextView versionValue;
    private UserSettings settings;
    private boolean binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_settings, container, false);
        themeValue = view.findViewById(R.id.themeValue);
        versionValue = view.findViewById(R.id.versionValue);

        versionValue.setText(BuildConfig.VERSION_NAME);

        view.findViewById(R.id.themeRow).setOnClickListener(v -> chooseTheme());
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
        final Context appContext = requireContext().getApplicationContext();
        AppExecutors.io().execute(() -> {
            SettingsDao dao = new SettingsDao(appContext);
            UserSettings loaded = dao.getUserSettings(userId);
            AppExecutors.main(() -> {
                if (!isAdded()) return;
                settings = loaded;
                binding = true;
                themeValue.setText(ThemeUtils.label(requireContext(), loaded.theme));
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

}
