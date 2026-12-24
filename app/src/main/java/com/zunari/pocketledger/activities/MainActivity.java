package com.zunari.pocketledger.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.zunari.pocketledger.R;
import com.zunari.pocketledger.fragments.DashboardFragment;
import com.zunari.pocketledger.fragments.ExploreFragment;
import com.zunari.pocketledger.fragments.ReportsFragment;
import com.zunari.pocketledger.fragments.SettingsFragment;
import com.zunari.pocketledger.fragments.ToolsFragment;
import com.zunari.pocketledger.fragments.TransactionsFragment;

public class MainActivity extends AppCompatActivity {

    private static final String STATE_CURRENT_TAB = "current_tab";

    private BottomNavigationView bottomNav;
    private FloatingActionButton fabAddTransaction;
    private int currentTabId = View.NO_ID;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setOnItemSelectedListener(item -> {
            updateAddTransactionVisibility(item.getItemId());
            if (item.getItemId() != currentTabId) {
                renderTab(item.getItemId());
            }
            return true;
        });

        fabAddTransaction = findViewById(R.id.fabAddTransaction);
        fabAddTransaction.setOnClickListener(v -> {
            startActivity(new Intent(this, EditTransactionActivity.class));
        });

        applySystemBarsAndInsets();

        if (savedInstanceState == null) {
            renderTab(R.id.nav_dashboard);
        } else {
            currentTabId = savedInstanceState.getInt(STATE_CURRENT_TAB, R.id.nav_dashboard);
            bottomNav.setSelectedItemId(currentTabId);
            updateAddTransactionVisibility(currentTabId);
        }
    }

    private void applySystemBarsAndInsets() {
        getWindow().setNavigationBarColor(ContextCompat.getColor(this, R.color.nav_bar_background));
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(
                getWindow(), getWindow().getDecorView());
        controller.setAppearanceLightNavigationBars(false);

        final int baseHeight = getResources().getDimensionPixelSize(R.dimen.bottom_nav_height);
        final int baseFabOffset = getResources().getDimensionPixelSize(R.dimen.fab_bottom_offset);
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav, (view, insets) -> {
            int bottomInset = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;

            ViewGroup.LayoutParams params = view.getLayoutParams();
            int targetHeight = baseHeight + bottomInset;
            if (params.height != targetHeight) {
                params.height = targetHeight;
                view.setLayoutParams(params);
            }
            if (view.getPaddingBottom() != bottomInset) {
                view.setPadding(view.getPaddingLeft(), view.getPaddingTop(),
                        view.getPaddingRight(), bottomInset);
            }

            if (fabAddTransaction != null) {
                ViewGroup.MarginLayoutParams fabParams =
                        (ViewGroup.MarginLayoutParams) fabAddTransaction.getLayoutParams();
                int targetMargin = baseFabOffset + bottomInset;
                if (fabParams.bottomMargin != targetMargin) {
                    fabParams.bottomMargin = targetMargin;
                    fabAddTransaction.setLayoutParams(fabParams);
                }
            }
            return insets;
        });
        ViewCompat.requestApplyInsets(bottomNav);
    }

    public void showTab(int itemId) {
        if (itemId == currentTabId) {
            return;
        }
        renderTab(itemId);
    }

    private void renderTab(int itemId) {
        Fragment fragment;
        String tag;
        if (itemId == R.id.nav_transactions) {
            fragment = new TransactionsFragment();
            tag = "transactions";
        } else if (itemId == R.id.nav_explore) {
            fragment = new ExploreFragment();
            tag = "explore";
        } else if (itemId == R.id.nav_tools) {
            fragment = new ToolsFragment();
            tag = "tools";
        } else if (itemId == R.id.nav_settings) {
            fragment = new SettingsFragment();
            tag = "settings";
        } else {
            fragment = new DashboardFragment();
            itemId = R.id.nav_dashboard;
            tag = "dashboard";
        }

        currentTabId = itemId;
        updateAddTransactionVisibility(itemId);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragmentContainer, fragment, tag)
                .commit();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putInt(STATE_CURRENT_TAB, currentTabId);
        super.onSaveInstanceState(outState);
    }

    private void updateAddTransactionVisibility(int itemId) {
        if (fabAddTransaction == null) {
            return;
        }
        fabAddTransaction.setVisibility(
                itemId == R.id.nav_explore ? View.GONE : View.VISIBLE);
    }

    public void openTransactions() {
        showTab(R.id.nav_transactions);
    }

    public void showReports() {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragmentContainer, new ReportsFragment(), "reports")
                .commit();
    }

    public void showMessage(String message) {
        if (message == null || message.trim().isEmpty()) {
            return;
        }
        View root = findViewById(android.R.id.content);
        Snackbar.make(root, message, Snackbar.LENGTH_LONG).show();
    }

    @Override
    protected void onStart() {
        super.onStart();
        updateAddTransactionVisibility(bottomNav.getSelectedItemId());
        bottomNav.post(() -> updateAddTransactionVisibility(bottomNav.getSelectedItemId()));
    }
}
