package com.zunari.pocketledger.fragments;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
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
import com.zunari.pocketledger.utils.Constants;
import com.zunari.pocketledger.utils.DateUtils;
import com.zunari.pocketledger.utils.LocalAccount;
import com.zunari.pocketledger.utils.Money;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

public class DashboardFragment extends Fragment {

    // Header elements
    private TextView greetingText;
    private TextView userName;
    private TextView dateText;
    private ImageView avatar;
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
    private FrameLayout savingsProgress;
    private TextView savingsProgressText;

    // Quick add
    private View quickAddButton;

    private boolean balanceHidden = false;
    private long totalBalanceMinor;
    private String currentDateFilter = "This month";
    private LocalDate customStartDate;
    private LocalDate customEndDate;

    private int refreshGeneration = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_dashboard, container, false);

        // Header elements
        greetingText = view.findViewById(R.id.greetingText);
        userName = view.findViewById(R.id.userName);
        dateText = view.findViewById(R.id.dateText);
        avatar = view.findViewById(R.id.avatar);
        notificationButton = view.findViewById(R.id.notificationButton);

        // Money cards - find through include parents
        View incomeCard = view.findViewById(R.id.incomeCard);
        View expenseCard = view.findViewById(R.id.expenseCard);
        incomeAmount = incomeCard.findViewById(R.id.incomeAmount);
        expenseAmount = expenseCard.findViewById(R.id.expenseAmount);

        // Wide rows - find through include parents
        view.findViewById(R.id.itemWideRowCategory).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CategoriesActivity.class)));
        View wideRowRecent = view.findViewById(R.id.itemWideRowRecent);
        viewAllTransactions = wideRowRecent.findViewById(R.id.viewAllTransactions);
        viewAllTransactions.setOnClickListener(v -> {
            if (requireActivity() instanceof MainActivity) {
                ((MainActivity) requireActivity()).openTransactions();
            }
        });

        // Recent transactions - find through include parent
        recentTransactionsRecyclerView = wideRowRecent.findViewById(R.id.recentTransactionsRecyclerView);
        recentTransactionsRecyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recentTransactionsEmpty = wideRowRecent.findViewById(R.id.recentTransactionsEmpty);

        // Savings card - find through include parent
        View savingsCard = view.findViewById(R.id.itemSavingsCard);
        savedAmount = savingsCard.findViewById(R.id.savedAmount);
        savingsTarget = savingsCard.findViewById(R.id.savingsTarget);
        savingsProgress = savingsCard.findViewById(R.id.savingsProgress);
        savingsProgressText = savingsCard.findViewById(R.id.savingsProgressText);

        // Quick add - find through include parent
        quickAddButton = view.findViewById(R.id.itemQuickAdd);
        quickAddButton.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EditTransactionActivity.class)));

        notificationButton.setOnClickListener(v -> {
            // Placeholder - notifications not yet implemented
        });

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    public void refresh() {
        if (!isAdded() || getView() == null) {
            return;
        }

        greetingText.setText(DateUtils.greeting());
        dateText.setText(DateUtils.dateForDisplay(DateUtils.today()));
        String name = LocalAccount.displayName(requireContext());
        userName.setText(name);
        // Avatar shows first letter of name
        String firstLetter = name.substring(0, 1).toUpperCase();
        avatar.setContentDescription(firstLetter);

        refreshData();
    }

    private void refreshData() {
        if (!isAdded() || getView() == null) {
            return;
        }

        final Context appContext = requireContext().getApplicationContext();
        final int generation = ++refreshGeneration;
        final String filter = currentDateFilter;
        final String[] dateRange = getDateRangeForFilter(filter);
        final String fromIso = dateRange[0];
        final String toIso = dateRange[1];

        AppExecutors.io().execute(() -> {
            DashboardRepository repository = new DashboardRepository(appContext);
            DashboardSummary summary = repository.load(userId(), fromIso, toIso);

            AppExecutors.main(() -> {
                if (!isRefreshActive(generation)) return;

                // Update income/expense amounts
                incomeAmount.setText(Money.format(summary.incomeMinor));
                expenseAmount.setText(Money.format(summary.expenseMinor));

                totalBalanceMinor = summary.totalBalanceMinor;

                // Load recent transactions
                loadRecentTransactions(appContext, generation, userId(), fromIso, toIso);

                // Update savings summary
                updateSavingsSummary(summary);
            });
        });
    }

    private String userId() {
        return com.zunari.pocketledger.utils.LocalAccount.userId(requireContext());
    }

    private boolean isRefreshActive(int generation) {
        if (generation != refreshGeneration || !isAdded() || getView() == null) {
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
            List<Transaction> transactions = new TransactionRepository(appContext)
                    .query(userId, null, null, null, fromIso, toIso, "newest");

            AppExecutors.main(() -> {
                if (!isRefreshActive(generation)) return;

                if (transactions.isEmpty()) {
                    recentTransactionsRecyclerView.setVisibility(View.GONE);
                    recentTransactionsEmpty.setVisibility(View.VISIBLE);
                } else {
                    recentTransactionsRecyclerView.setVisibility(View.VISIBLE);
                    recentTransactionsEmpty.setVisibility(View.GONE);
                    RecentTransactionsAdapter adapter = new RecentTransactionsAdapter(transactions);
                    recentTransactionsRecyclerView.setAdapter(adapter);
                }
            });
        });
    }

    private void updateSavingsSummary(DashboardSummary summary) {
        long periodNet = summary.monthIncomeMinor - summary.monthExpenseMinor;
        savedAmount.setText(Money.format(periodNet));
        savingsTarget.setText(Money.format(summary.monthIncomeMinor));
        if (summary.monthIncomeMinor > 0) {
            long rawProgress = (periodNet * 100L) / summary.monthIncomeMinor;
            int progress = (int) Math.max(0, Math.min(100, rawProgress));
            // Set progress width on the progress bar frame
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) savingsProgress.getLayoutParams();
            params.width = (int) (getResources().getDisplayMetrics().widthPixels * progress / 100f);
            savingsProgress.setLayoutParams(params);
            savingsProgressText.setText(progress + "% of income saved");
        } else {
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) savingsProgress.getLayoutParams();
            params.width = 0;
            savingsProgress.setLayoutParams(params);
            savingsProgressText.setText("No income in period");
        }
    }

    // Balance toggle removed in new design - balances always visible
}
