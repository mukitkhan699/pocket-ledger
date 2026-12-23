package com.pocketledger.activities;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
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
import com.pocketledger.R;
import com.pocketledger.fragments.DashboardFragment;
import com.pocketledger.fragments.ExploreFragment;
import com.pocketledger.fragments.SettingsFragment;
import com.pocketledger.fragments.ToolsFragment;
import com.pocketledger.fragments.TransactionsFragment;
import com.pocketledger.models.Session;
import com.pocketledger.utils.Constants;
import com.pocketledger.utils.SessionManager;
import com.pocketledger.workers.WorkerScheduler;

public class MainActivity extends AppCompatActivity {

    private static final String STATE_CURRENT_TAB = "current_tab";

    private BottomNavigationView bottomNav;
    private FloatingActionButton fabAddTransaction;
    private BroadcastReceiver syncReceiver;
    private boolean isProgrammaticNavigation = false;
    private int currentTabId = View.NO_ID;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Session session = SessionManager.get(this).getSession();
        if (session == null) {
            startActivity(new Intent(this, AuthActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);
        bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setOnItemSelectedListener(item -> {
            updateAddTransactionVisibility(item.getItemId());
            if (!isProgrammaticNavigation) {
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
            isProgrammaticNavigation = true;
            bottomNav.setSelectedItemId(currentTabId);
            isProgrammaticNavigation = false;
            updateAddTransactionVisibility(currentTabId);
        }
        WorkerScheduler.scheduleAll(this);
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
            updateAddTransactionVisibility(itemId);
            return;
        }
        isProgrammaticNavigation = true;
        bottomNav.setSelectedItemId(itemId);
        isProgrammaticNavigation = false;
        renderTab(itemId);
    }

    private void renderTab(int itemId) {
        if (itemId == currentTabId) {
            updateAddTransactionVisibility(itemId);
            return;
        }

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
        syncReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null) {
                    return;
                }
                if (Constants.ACTION_AUTH_EXPIRED.equals(intent.getAction())) {
                    SessionManager.get(MainActivity.this).clear();
                    startActivity(new Intent(MainActivity.this, AuthActivity.class));
                    finish();
                    return;
                }
                String message = intent.getStringExtra(Constants.EXTRA_SYNC_MESSAGE);
                boolean success = intent.getBooleanExtra(Constants.EXTRA_SYNC_SUCCESS, false);
                if (message != null && !message.trim().isEmpty()
                        && !message.equals(getString(R.string.sync_complete))) {
                    showMessage(message);
                }
                Fragment fragment = getSupportFragmentManager().findFragmentById(R.id.fragmentContainer);
                if (success && fragment instanceof DashboardFragment) {
                    ((DashboardFragment) fragment).refresh();
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Constants.ACTION_SYNC_STATUS);
        filter.addAction(Constants.ACTION_AUTH_EXPIRED);
        ContextCompat.registerReceiver(this, syncReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @Override
    protected void onStop() {
        if (syncReceiver != null) {
            unregisterReceiver(syncReceiver);
            syncReceiver = null;
        }
        super.onStop();
    }
}
