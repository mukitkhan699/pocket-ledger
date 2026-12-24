package com.zunari.pocketledger.activities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.zunari.pocketledger.R;
import com.zunari.pocketledger.adapters.CategoryAdapter;
import com.zunari.pocketledger.customviews.SegmentedControl;
import com.zunari.pocketledger.models.Category;
import com.zunari.pocketledger.repositories.CategoryRepository;
import com.zunari.pocketledger.utils.AppExecutors;
import com.zunari.pocketledger.utils.CategoryIcons;
import com.zunari.pocketledger.utils.Constants;
import com.zunari.pocketledger.utils.LoadingStateHelper;
import com.zunari.pocketledger.utils.LocalAccount;
import com.zunari.pocketledger.utils.SubmissionGuard;
import com.zunari.pocketledger.utils.UiUtils;

import java.util.ArrayList;
import java.util.List;

public class CategoriesActivity extends AppCompatActivity {

    private CategoryRepository repository;
    private CategoryAdapter adapter;
    private RecyclerView list;
    private View empty;
    private String filter = "";
    private List<Category> current = new ArrayList<>();
    private LoadingStateHelper loadingHelper;
    private final SubmissionGuard categorySaveGuard = new SubmissionGuard();
    private final SubmissionGuard categoryDeleteGuard = new SubmissionGuard();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_categories);
        repository = new CategoryRepository(this);
        list = findViewById(R.id.categoriesList);
        empty = findViewById(R.id.categoriesEmpty);
        SegmentedControl categoryFilter = findViewById(R.id.categoryFilter);
        categoryFilter.setItems(new String[]{"All", "Expense", "Income"},
                new String[]{"", Constants.TYPE_EXPENSE, Constants.TYPE_INCOME});
        categoryFilter.setOnSelectionChanged((index, value) -> {
            filter = value == null ? "" : value;
            load();
        });
        adapter = new CategoryAdapter(new CategoryAdapter.Listener() {
            @Override
            public void onEdit(Category category) {
                showDialog(category);
            }

            @Override
            public void onDelete(Category category) {
                confirmDelete(category);
            }
        });
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        findViewById(R.id.addCategoryButton).setOnClickListener(v -> showDialog(null));
        loadingHelper = new LoadingStateHelper(
                findViewById(R.id.categoriesContent),
                findViewById(R.id.categoriesLoading));
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        String userId = LocalAccount.userId(this);
        String type = filter.isEmpty() ? null : filter;
        loadingHelper.showLoading();
        AppExecutors.io().execute(() -> {
            List<Category> categories = repository.list(userId, type);
            AppExecutors.main(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                loadingHelper.hideLoading();
                current = categories;
                adapter.setItems(categories);
                boolean isEmpty = categories.isEmpty();
                list.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
                empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            });
        });
    }

    private void showDialog(Category existing) {
        String userId = LocalAccount.userId(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_category_edit, null, false);
        TextInputLayout nameLayout = view.findViewById(R.id.categoryNameLayout);
        TextInputEditText nameInput = view.findViewById(R.id.categoryNameInput);
        SegmentedControl typeControl = view.findViewById(R.id.categoryTypeControl);
        SwitchMaterial foodSwitch = view.findViewById(R.id.categoryFoodSwitch);
        Spinner iconSpinner = view.findViewById(R.id.iconSpinner);
        Spinner colorSpinner = view.findViewById(R.id.colorSpinner);
        View savingIndicator = view.findViewById(R.id.categorySavingIndicator);
        View modalClose = view.findViewById(R.id.modalClose);

        typeControl.setItems(new String[]{"Expense", "Income"},
                new String[]{Constants.TYPE_EXPENSE, Constants.TYPE_INCOME});
        typeControl.setSelectedValue(existing == null ? Constants.TYPE_EXPENSE : existing.type);
        List<String> iconLabels = new ArrayList<>();
        for (String key : CategoryIcons.ICON_KEYS) {
            iconLabels.add(capitalize(key));
        }
        iconSpinner.setAdapter(new ArrayAdapter<>(this, R.layout.item_dropdown, iconLabels));
        String[] colorLabels = {"Emerald", "Coral", "Amber", "Blue", "Violet",
                "Pink", "Cyan", "Gold", "Rose", "Slate"};
        colorSpinner.setAdapter(new ArrayAdapter<>(this, R.layout.item_dropdown, colorLabels));
        if (existing != null) {
            nameInput.setText(existing.name);
            foodSwitch.setChecked(existing.isFood);
            int iconIndex = CategoryIcons.ICON_KEYS.indexOf(existing.icon);
            iconSpinner.setSelection(Math.max(0, iconIndex));
            int colorIndex = CategoryIcons.COLORS.indexOf(existing.color);
            colorSpinner.setSelection(Math.max(0, colorIndex));
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? R.string.new_category : R.string.edit_category)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();
        if (modalClose != null) {
            modalClose.setOnClickListener(v -> {
                if (!categorySaveGuard.isInFlight()) {
                    dialog.dismiss();
                }
            });
        }
        dialog.setOnShowListener(d -> {
            Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Button negative = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            positive.setOnClickListener(v -> {
                if (categorySaveGuard.isInFlight()) {
                    return;
                }
                nameLayout.setError(null);
                String name = nameInput.getText() == null
                        ? "" : nameInput.getText().toString().trim();
                if (name.isEmpty()) {
                    nameLayout.setError(getString(R.string.error_name));
                    return;
                }
                String type = typeControl.getSelectedValue();
                String icon = CategoryIcons.ICON_KEYS.get(iconSpinner.getSelectedItemPosition());
                String color = CategoryIcons.COLORS.get(colorSpinner.getSelectedItemPosition());
                boolean isFood = foodSwitch.isChecked();
                String excludeId = existing == null ? null : existing.id;
                if (!categorySaveGuard.begin()) {
                    return;
                }
                positive.setEnabled(false);
                if (negative != null) {
                    negative.setEnabled(false);
                }
                if (modalClose != null) {
                    modalClose.setEnabled(false);
                }
                nameInput.setEnabled(false);
                typeControl.setControlEnabled(false);
                foodSwitch.setEnabled(false);
                iconSpinner.setEnabled(false);
                colorSpinner.setEnabled(false);
                savingIndicator.setVisibility(View.VISIBLE);
                dialog.setCancelable(false);
                dialog.setCanceledOnTouchOutside(false);
                AppExecutors.io().execute(() -> {
                    boolean exists = false;
                    boolean success = true;
                    try {
                        exists = repository.nameExists(userId, name, excludeId);
                        if (!exists) {
                            if (existing == null) {
                                repository.create(userId, name, type, icon, color, isFood);
                            } else {
                                Category updated = new Category();
                                updated.id = existing.id;
                                updated.userId = existing.userId;
                                updated.name = name;
                                updated.type = type;
                                updated.icon = icon;
                                updated.color = color;
                                updated.isDefault = existing.isDefault;
                                updated.isFood = isFood;
                                updated.createdAt = existing.createdAt;
                                updated.updatedAt = existing.updatedAt;
                                updated.deleted = existing.deleted;
                                repository.update(updated);
                            }
                        }
                    } catch (Exception e) {
                        success = false;
                    }
                    final boolean existsResult = exists;
                    final boolean successResult = success;
                    AppExecutors.main(() -> {
                        categorySaveGuard.end();
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        positive.setEnabled(true);
                        if (negative != null) {
                            negative.setEnabled(true);
                        }
                        if (modalClose != null) {
                            modalClose.setEnabled(true);
                        }
                        nameInput.setEnabled(true);
                        typeControl.setControlEnabled(true);
                        foodSwitch.setEnabled(true);
                        iconSpinner.setEnabled(true);
                        colorSpinner.setEnabled(true);
                        savingIndicator.setVisibility(View.GONE);
                        dialog.setCancelable(true);
                        dialog.setCanceledOnTouchOutside(true);
                        if (!successResult) {
                            nameLayout.setError(getString(R.string.error_save_failed));
                            return;
                        }
                        if (existsResult) {
                            nameLayout.setError(getString(R.string.category_exists));
                            return;
                        }
                        dialog.dismiss();
                        load();
                    });
                });
            });
        });
        dialog.show();
    }

    private void confirmDelete(Category category) {
        if (categoryDeleteGuard.isInFlight()) {
            return;
        }
        String userId = LocalAccount.userId(this);
        UiUtils.confirm(this, getString(R.string.confirm_delete_category),
                getString(R.string.delete_category_message), getString(R.string.yes_delete),
                () -> {
                    if (!categoryDeleteGuard.begin()) {
                        return;
                    }
                    loadingHelper.showLoading();
                    AppExecutors.io().execute(() -> {
                        boolean success = true;
                        try {
                            repository.delete(userId, category.id);
                        } catch (Exception e) {
                            success = false;
                        }
                        final boolean deleted = success;
                        AppExecutors.main(() -> {
                            categoryDeleteGuard.end();
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            if (deleted) {
                                load();
                            } else {
                                loadingHelper.hideLoading();
                                Toast.makeText(this, R.string.error_delete_failed,
                                        Toast.LENGTH_LONG).show();
                            }
                        });
                    });
                });
    }

    private String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return value.substring(0, 1).toUpperCase() + value.substring(1);
    }
}
