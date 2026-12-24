package com.zunari.pocketledger.fragments;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.zunari.pocketledger.R;
import com.zunari.pocketledger.activities.CategoriesActivity;
import com.zunari.pocketledger.activities.EditTransactionActivity;
import com.zunari.pocketledger.activities.MainActivity;
import com.zunari.pocketledger.adapters.RecentTransactionsAdapter;
import com.zunari.pocketledger.models.DashboardSummary;
import com.zunari.pocketledger.models.Transaction;
import com.zunari.pocketledger.repositories.DashboardRepository;
import com.zunari.pocketledger.repositories.TransactionRepository;
import com.zunari.pocketledger.utils.AppExecutors;
import com.zunari.pocketledger.utils.DateUtils;
import com.zunari.pocketledger.utils.LoadingStateHelper;
import com.zunari.pocketledger.utils.LocalAccount;
import com.zunari.pocketledger.utils.Money;
import com.zunari.pocketledger.utils.RequestGeneration;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

public class DashboardFragment extends Fragment {

    private static final String TAG = "DashboardFragment";

    // Header elements
    private TextView greetingText;
    private TextView userName;
    private TextView dateText;
    private ImageButton notificationButton;

    // Money cards
    private TextView incomeAmount;
    private TextView expenseAmount;

    // Wide rows
    private TextView viewAllTransactions;

    // Recent transactions
    private RecyclerView recentTransactionsRecyclerView;
    private LinearLayout recentTransactionsEmpty;

    // Savings card
    private TextView savedAmount;
    private TextView savingsTarget;
    private View savingsProgress;
    private TextView savingsProgressText;

    // Quick add
    private View quickAddButton;
    private LoadingStateHelper loadingHelper;

    private boolean balanceHidden = false;
    private long totalBalanceMinor;
    private String currentDateFilter = "This month";
    private LocalDate customStartDate;
    private LocalDate customEndDate;

    private final RequestGeneration refreshGeneration = new RequestGeneration();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_dashboard, container, false);

        // Header elements
        greetingText = view.findViewById(R.id.greetingText);
        userName = view.findViewById(R.id.userName);
        dateText = view.findViewById(R.id.dateText);
        notificationButton = view.findViewById(R.id.notificationButton);

        // Money cards
        incomeAmount = view.findViewById(R.id.incomeAmount);
        expenseAmount = view.findViewById(R.id.expenseAmount);

        // Wide rows
        view.findViewById(R.id.itemWideRowCategory).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CategoriesActivity.class)));
        viewAllTransactions = view.findViewById(R.id.viewAllTransactions);
        viewAllTransactions.setOnClickListener(v -> {
            if (requireActivity() instanceof MainActivity) {
                ((MainActivity) requireActivity()).openTransactions();
            }
        });

        // Recent transactions
        recentTransactionsRecyclerView = view.findViewById(R.id.recentTransactionsRecyclerView);
        recentTransactionsRecyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recentTransactionsEmpty = view.findViewById(R.id.recentTransactionsEmpty);

        // Savings card
        savedAmount = view.findViewById(R.id.savedAmount);
        savingsTarget = view.findViewById(R.id.savingsTarget);
        savingsProgress = view.findViewById(R.id.savingsProgress);
        savingsProgressText = view.findViewById(R.id.savingsProgressText);

        // Quick add
        quickAddButton = view.findViewById(R.id.itemQuickAdd);
        quickAddButton.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EditTransactionActivity.class)));

        notificationButton.setOnClickListener(v -> {
            // Placeholder - notifications not yet implemented
        });

        loadingHelper = new LoadingStateHelper(
                view.findViewById(R.id.dashboardContent),
                view.findViewById(R.id.dashboardLoading));

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    public void onDestroyView() {
        refreshGeneration.invalidate();
        super.onDestroyView();
    }

    public void refresh() {
        if (!isAdded() || getView() == null) {
            return;
        }

        greetingText.setText(DateUtils.greeting());
        dateText.setText(DateUtils.dateForDisplay(DateUtils.today()));
        String name = LocalAccount.displayName(requireContext());
        userName.setText(name);

        refreshData();
    }

    private void refreshData() {
        if (!isAdded() || getView() == null) {
            return;
        }

        final Context appContext = requireContext().getApplicationContext();
        final int generation = refreshGeneration.next();
        final String filter = currentDateFilter;
        final String[] dateRange = getDateRangeForFilter(filter);
        final String fromIso = dateRange[0];
        final String toIso = dateRange[1];
        final String userId = LocalAccount.userId(appContext);

        loadingHelper.showLoading();
        AppExecutors.io().execute(() -> {
            DashboardSummary summary;
            try {
                DashboardRepository repository = new DashboardRepository(appContext);
                summary = repository.load(userId, fromIso, toIso);
            } catch (RuntimeException e) {
                Log.e(TAG, "Failed to load dashboard summary", e);
                hideLoadingAfterFailure(generation);
                return;
            }

            AppExecutors.main(() -> {
                if (!isRefreshActive(generation)) return;

                try {
                    incomeAmount.setText(Money.format(summary.monthIncomeMinor));
                    expenseAmount.setText(Money.format(summary.monthExpenseMinor));

                    totalBalanceMinor = summary.totalBalanceMinor;

                    updateSavingsSummary(summary);
                    loadRecentTransactions(appContext, generation, userId, fromIso, toIso);
                } catch (RuntimeException e) {
                    Log.e(TAG, "Failed to bind dashboard summary", e);
                    loadingHelper.hideLoading();
                }
            });
        });
    }

    private void hideLoadingAfterFailure(int generation) {
        AppExecutors.main(() -> {
            if (isRefreshActive(generation)) {
                loadingHelper.hideLoading();
            }
        });
    }

    private boolean isRefreshActive(int generation) {
        if (!refreshGeneration.isCurrent(generation) || !isAdded() || getView() == null) {
            return false;
        }
        return getViewLifecycleOwner().getLifecycle().getCurrentState()
                .isAtLeast(Lifecycle.State.STARTED);
    }

    private String[] getDateRangeForFilter(String filter) {
        LocalDate today = DateUtils.today();
        LocalDate start, end;

        switch (filter) {
            case "This month":
                start = DateUtils.startOfMonth(today);
                end = DateUtils.endOfMonth(today);
                break;
            case "Last month":
                start = DateUtils.startOfMonth(today.minusMonths(1));
                end = DateUtils.endOfMonth(today.minusMonths(1));
                break;
            case "This year":
                start = DateUtils.startOfYear(today);
                end = DateUtils.endOfYear(today);
                break;
            case "Last year":
                start = DateUtils.startOfYear(today.minusYears(1));
                end = DateUtils.endOfYear(today.minusYears(1));
                break;
            case "Custom":
                if (customStartDate != null && customEndDate != null) {
                    start = customStartDate;
                    end = customEndDate;
                } else {
                    start = DateUtils.startOfMonth(today);
                    end = DateUtils.endOfMonth(today);
                }
                break;
            default:
                start = DateUtils.startOfMonth(today);
                end = DateUtils.endOfMonth(today);
                break;
        }

        return new String[]{
                DateUtils.startOfDayIso(start),
                DateUtils.endOfDayIso(end)
        };
    }

    private void loadRecentTransactions(Context appContext, int generation,
                                        String userId, String fromIso, String toIso) {
        AppExecutors.io().execute(() -> {
            List<Transaction> transactions;
            try {
                transactions = new TransactionRepository(appContext)
                        .query(userId, null, null, null, fromIso, toIso, "newest");
            } catch (RuntimeException e) {
                Log.e(TAG, "Failed to load recent transactions", e);
                hideLoadingAfterFailure(generation);
                return;
            }

            AppExecutors.main(() -> {
                if (!isRefreshActive(generation)) return;
                try {
                    if (transactions.isEmpty()) {
                        recentTransactionsRecyclerView.setVisibility(View.GONE);
                        recentTransactionsEmpty.setVisibility(View.VISIBLE);
                    } else {
                        recentTransactionsRecyclerView.setVisibility(View.VISIBLE);
                        recentTransactionsEmpty.setVisibility(View.GONE);
                        RecentTransactionsAdapter adapter = new RecentTransactionsAdapter(transactions);
                        recentTransactionsRecyclerView.setAdapter(adapter);
                    }
                } catch (RuntimeException e) {
                    Log.e(TAG, "Failed to bind recent transactions", e);
                } finally {
                    loadingHelper.hideLoading();
                }
            });
        });
    }

    private void updateSavingsSummary(DashboardSummary summary) {
        long periodNet = summary.monthIncomeMinor - summary.monthExpenseMinor;
        savedAmount.setText(Money.format(periodNet));
        savingsTarget.setText(Money.format(summary.monthIncomeMinor));
        int progress = 0;
        if (summary.monthIncomeMinor > 0) {
            long rawProgress = (periodNet * 100L) / summary.monthIncomeMinor;
            progress = (int) Math.max(0, Math.min(100, rawProgress));
            savingsProgressText.setText(progress + "% of income saved");
        } else {
            savingsProgressText.setText("No income in period");
        }
        updateSavingsProgress(progress);
    }

    private void updateSavingsProgress(int progress) {
        ViewGroup parent = (ViewGroup) savingsProgress.getParent();
        if (parent == null || parent.getChildCount() < 2) {
            return;
        }
        View track = parent.getChildAt(1);

        LinearLayout.LayoutParams fillParams =
                (LinearLayout.LayoutParams) savingsProgress.getLayoutParams();
        fillParams.width = 0;
        fillParams.weight = progress;
        savingsProgress.setLayoutParams(fillParams);

        LinearLayout.LayoutParams trackParams =
                (LinearLayout.LayoutParams) track.getLayoutParams();
        trackParams.width = 0;
        trackParams.weight = 100 - progress;
        track.setLayoutParams(trackParams);
    }
}
