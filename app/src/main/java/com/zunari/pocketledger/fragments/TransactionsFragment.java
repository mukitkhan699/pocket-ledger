package com.zunari.pocketledger.fragments;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.zunari.pocketledger.R;
import com.zunari.pocketledger.activities.TransactionDetailActivity;
import com.zunari.pocketledger.adapters.TransactionAdapter;
import com.zunari.pocketledger.models.Category;
import com.zunari.pocketledger.models.Transaction;
import com.zunari.pocketledger.repositories.CategoryRepository;
import com.zunari.pocketledger.repositories.TransactionRepository;
import com.zunari.pocketledger.utils.AppExecutors;
import com.zunari.pocketledger.utils.DateUtils;
import com.zunari.pocketledger.utils.Money;
import com.zunari.pocketledger.utils.LocalAccount;
import com.zunari.pocketledger.utils.RequestGeneration;
import com.zunari.pocketledger.utils.UiUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class TransactionsFragment extends Fragment {

    private EditText searchInput;
    private TextView filterSummary;
    private TextView txSubtitle;
    private RecyclerView list;
    private View empty;
    private View emptyStateContent;
    private TextView emptyTitle;
    private TextView emptyHint;
    private Button emptyResetButton;
    private TransactionAdapter adapter;
    private Chip chipAll;
    private Chip chipIncome;
    private Chip chipExpense;
    private LinearLayout chipContainer;
    private LinearLayout summaryContainer;
    private MaterialCardView cardIn;
    private MaterialCardView cardOut;
    private MaterialCardView cardNet;
    private TextView amountIn;
    private TextView amountOut;
    private TextView amountNet;
    private String type;
    private String categoryId;
    private String categoryName;
    private String sort = "newest";
    private LocalDate fromDate;
    private LocalDate toDate;
    private long totalIncomeMinor;
    private long totalExpenseMinor;
    private final RequestGeneration loadGeneration = new RequestGeneration();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_transactions, container, false);
        searchInput = view.findViewById(R.id.searchInput);
        filterSummary = view.findViewById(R.id.filterSummary);
        txSubtitle = view.findViewById(R.id.txSubtitle);
        list = view.findViewById(R.id.transactionsList);
        empty = view.findViewById(R.id.transactionsEmpty);
        emptyStateContent = view.findViewById(R.id.emptyStateContent);
        emptyTitle = view.findViewById(R.id.emptyTitle);
        emptyHint = view.findViewById(R.id.emptyHint);
        emptyResetButton = view.findViewById(R.id.emptyResetButton);

        chipAll = view.findViewById(R.id.chipAll);
        chipIncome = view.findViewById(R.id.chipIncome);
        chipExpense = view.findViewById(R.id.chipExpense);
        chipContainer = view.findViewById(R.id.chipContainer);

        summaryContainer = view.findViewById(R.id.summaryContainer);
        cardIn = view.findViewById(R.id.cardIn);
        cardOut = view.findViewById(R.id.cardOut);
        cardNet = view.findViewById(R.id.cardNet);
        amountIn = view.findViewById(R.id.amountIn);
        amountOut = view.findViewById(R.id.amountOut);
        amountNet = view.findViewById(R.id.amountNet);

        applyResponsiveLayout(view);

        adapter = new TransactionAdapter(new TransactionAdapter.Listener() {
            @Override
            public void onClick(Transaction transaction) {
                Intent intent = new Intent(requireContext(), TransactionDetailActivity.class);
                intent.putExtra(TransactionDetailActivity.EXTRA_TRANSACTION_ID, transaction.id);
                startActivity(intent);
            }

            @Override
            public void onLongClick(Transaction transaction) {
                confirmDelete(transaction);
            }
        });
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                load();
            }
        });
        view.findViewById(R.id.filterButton).setOnClickListener(v -> openFilter());

        chipAll.setOnClickListener(v -> {
            type = null;
            updateChipSelection();
            load();
        });
        chipIncome.setOnClickListener(v -> {
            type = "income";
            updateChipSelection();
            load();
        });
        chipExpense.setOnClickListener(v -> {
            type = "expense";
            updateChipSelection();
            load();
        });

        emptyResetButton.setOnClickListener(v -> {
            searchInput.setText("");
            type = null;
            categoryId = null;
            categoryName = null;
            sort = "newest";
            fromDate = null;
            toDate = null;
            updateChipSelection();
            load();
        });

        updateChipSelection();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        updateChipSelection();
        load();
    }

    @Override
    public void onDestroyView() {
        loadGeneration.invalidate();
        super.onDestroyView();
    }

    private void load() {
        final int generation = loadGeneration.next();
        String userId = LocalAccount.userId(requireContext());
        String search = searchInput.getText() == null ? "" : searchInput.getText().toString().trim();
        String fromIso = fromDate == null ? null : DateUtils.startOfDayIso(fromDate);
        String toIso = toDate == null ? null : DateUtils.endOfDayIso(toDate);
        updateFilterSummary();
        final Context appContext = requireContext().getApplicationContext();
        AppExecutors.io().execute(() -> {
            List<Transaction> transactions = new TransactionRepository(appContext)
                    .query(userId, search, categoryId, type, fromIso, toIso, sort);
            AppExecutors.main(() -> {
                if (!isAdded() || getView() == null
                        || !loadGeneration.isCurrent(generation)) {
                    return;
                }
                adapter.setItems(transactions);
                boolean isEmpty = transactions.isEmpty();
                list.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
                empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);

                // Compute summary totals from the already-loaded query result
                long income = 0L;
                long expense = 0L;
                for (Transaction t : transactions) {
                    if (t.isIncome()) {
                        income += t.amountMinor;
                    } else {
                        expense += t.amountMinor;
                    }
                }
                totalIncomeMinor = income;
                totalExpenseMinor = expense;

                // Update subtitle with count
                int count = transactions.size();
                txSubtitle.setText(getString(R.string.tx_subtitle, count));

                // Update summary cards
                updateSummaryCards();

                // Update empty state
                updateEmptyState(isEmpty);
            });
        });
    }

    private void updateFilterSummary() {
        List<String> parts = new ArrayList<>();
        if (type != null) {
            parts.add("income".equals(type) ? "Income" : "Expense");
        }
        if (categoryName != null) {
            parts.add(categoryName);
        }
        if (fromDate != null || toDate != null) {
            String from = fromDate == null ? "Start" : DateUtils.dateForDisplay(fromDate);
            String to = toDate == null ? "Today" : DateUtils.dateForDisplay(toDate);
            parts.add(from + " – " + to);
        }
        if (parts.isEmpty()) {
            filterSummary.setVisibility(View.GONE);
        } else {
            filterSummary.setText(String.join(" · ", parts));
            filterSummary.setVisibility(View.VISIBLE);
        }
    }

    private void openFilter() {
        String userId = LocalAccount.userId(requireContext());
        final Context appContext = requireContext().getApplicationContext();
        AppExecutors.io().execute(() -> {
            List<Category> categories = new CategoryRepository(appContext).list(userId, null);
            AppExecutors.main(() -> {
                if (isAdded()) {
                    showFilterDialog(categories);
                }
            });
        });
    }

    private void showFilterDialog(List<Category> categories) {
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_filter, null, false);
        MaterialAutoCompleteTextView typeInput = view.findViewById(R.id.filterType);
        MaterialAutoCompleteTextView categoryInput = view.findViewById(R.id.filterCategory);
        MaterialAutoCompleteTextView sortInput = view.findViewById(R.id.filterSort);
        TextView fromValue = view.findViewById(R.id.filterFromValue);
        TextView toValue = view.findViewById(R.id.filterToValue);
        View fromRow = view.findViewById(R.id.filterFromRow);
        View toRow = view.findViewById(R.id.filterToRow);

        String[] typeLabels = {"All types", "Income", "Expense"};
        String[] typeValues = {null, "income", "expense"};
        typeInput.setAdapter(new ArrayAdapter<>(requireContext(),
                R.layout.item_dropdown, typeLabels));
        typeInput.setText(type == null ? typeLabels[0] : ("income".equals(type) ? "Income" : "Expense"), false);
        final String[] chosenType = {type};
        typeInput.setOnItemClickListener((parent, v, position, id) -> chosenType[0] = typeValues[position]);

        List<String> categoryLabels = new ArrayList<>();
        List<String> categoryIds = new ArrayList<>();
        categoryLabels.add("All categories");
        categoryIds.add(null);
        for (Category category : categories) {
            categoryLabels.add(category.name);
            categoryIds.add(category.id);
        }
        categoryInput.setAdapter(new ArrayAdapter<>(requireContext(),
                R.layout.item_dropdown, categoryLabels));
        int selectedCategory = categoryId == null ? 0 : categoryIds.indexOf(categoryId);
        categoryInput.setText(categoryLabels.get(Math.max(0, selectedCategory)), false);
        final String[] chosenCategory = {categoryId};
        final String[] chosenCategoryName = {categoryName};
        categoryInput.setOnItemClickListener((parent, v, position, id) -> {
            chosenCategory[0] = categoryIds.get(position);
            chosenCategoryName[0] = position == 0 ? null : categoryLabels.get(position);
        });

        String[] sortLabels = {"Newest first", "Oldest first", "Amount: high to low", "Amount: low to high"};
        String[] sortValues = {"newest", "oldest", "amount_high", "amount_low"};
        sortInput.setAdapter(new ArrayAdapter<>(requireContext(),
                R.layout.item_dropdown, sortLabels));
        int selectedSort = 0;
        for (int i = 0; i < sortValues.length; i++) {
            if (sortValues[i].equals(sort)) {
                selectedSort = i;
            }
        }
        sortInput.setText(sortLabels[selectedSort], false);
        final String[] chosenSort = {sort};
        sortInput.setOnItemClickListener((parent, v, position, id) -> chosenSort[0] = sortValues[position]);

        final LocalDate[] chosenFrom = {fromDate};
        final LocalDate[] chosenTo = {toDate};
        fromValue.setText(fromDate == null ? "Any" : DateUtils.dateForDisplay(fromDate));
        toValue.setText(toDate == null ? "Any" : DateUtils.dateForDisplay(toDate));
        fromRow.setOnClickListener(v -> pickDate(chosenFrom[0], date -> {
            chosenFrom[0] = date;
            fromValue.setText(DateUtils.dateForDisplay(date));
        }));
        toRow.setOnClickListener(v -> pickDate(chosenTo[0], date -> {
            chosenTo[0] = date;
            toValue.setText(DateUtils.dateForDisplay(date));
        }));

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.filter)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.apply, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    type = chosenType[0];
                    categoryId = chosenCategory[0];
                    categoryName = chosenCategoryName[0];
                    sort = chosenSort[0];
                    fromDate = chosenFrom[0];
                    toDate = chosenTo[0];
                    updateChipSelection();
                    dialog.dismiss();
                    load();
                }));
        dialog.show();
        view.findViewById(R.id.clearFilters).setOnClickListener(v -> {
            type = null;
            categoryId = null;
            categoryName = null;
            sort = "newest";
            fromDate = null;
            toDate = null;
            updateChipSelection();
            dialog.dismiss();
            load();
        });
    }

    private interface DateCallback {
        void onDate(LocalDate date);
    }

    private void pickDate(LocalDate current, DateCallback callback) {
        LocalDate base = current == null ? DateUtils.today() : current;
        DatePickerDialog picker = new DatePickerDialog(requireContext(),
                (view, year, month, dayOfMonth) ->
                        callback.onDate(LocalDate.of(year, month + 1, dayOfMonth)),
                base.getYear(), base.getMonthValue() - 1, base.getDayOfMonth());
        picker.show();
    }

    private void updateChipSelection() {
        boolean allSelected = type == null;
        boolean incomeSelected = "income".equals(type);
        boolean expenseSelected = "expense".equals(type);

        int selectedBg = ContextCompat.getColor(requireContext(), R.color.chip_selected_bg);
        int selectedText = ContextCompat.getColor(requireContext(), R.color.chip_selected_text);
        int unselectedBg = ContextCompat.getColor(requireContext(), R.color.chip_unselected_bg);
        int unselectedText = ContextCompat.getColor(requireContext(), R.color.chip_unselected_text);

        chipAll.setChipBackgroundColor(
                allSelected ? android.content.res.ColorStateList.valueOf(selectedBg)
                        : android.content.res.ColorStateList.valueOf(unselectedBg));
        chipAll.setTextColor(
                allSelected ? android.content.res.ColorStateList.valueOf(selectedText)
                        : android.content.res.ColorStateList.valueOf(unselectedText));

        chipIncome.setChipBackgroundColor(
                incomeSelected ? android.content.res.ColorStateList.valueOf(selectedBg)
                        : android.content.res.ColorStateList.valueOf(unselectedBg));
        chipIncome.setTextColor(
                incomeSelected ? android.content.res.ColorStateList.valueOf(selectedText)
                        : android.content.res.ColorStateList.valueOf(unselectedText));

        chipExpense.setChipBackgroundColor(
                expenseSelected ? android.content.res.ColorStateList.valueOf(selectedBg)
                        : android.content.res.ColorStateList.valueOf(unselectedBg));
        chipExpense.setTextColor(
                expenseSelected ? android.content.res.ColorStateList.valueOf(selectedText)
                        : android.content.res.ColorStateList.valueOf(unselectedText));
    }

    private void applyResponsiveLayout(View view) {
        int widthDp = getResources().getConfiguration().screenWidthDp;
        if (widthDp <= 0) {
            float density = getResources().getDisplayMetrics().density;
            widthDp = (int) (getResources().getDisplayMetrics().widthPixels / density);
        }

        if (summaryContainer != null) {
            summaryContainer.setOrientation(widthDp < 360 ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            int margin = widthDp < 360 ? dp(8) : dp(6);
            for (int i = 0; i < summaryContainer.getChildCount(); i++) {
                View child = summaryContainer.getChildAt(i);
                android.view.ViewGroup.MarginLayoutParams params =
                        (android.view.ViewGroup.MarginLayoutParams) child.getLayoutParams();
                if (widthDp < 360) {
                    params.topMargin = margin;
                    params.bottomMargin = margin;
                    params.leftMargin = 0;
                    params.rightMargin = 0;
                } else {
                    params.topMargin = 0;
                    params.bottomMargin = 0;
                    params.leftMargin = i == 0 ? 0 : margin;
                    params.rightMargin = i == summaryContainer.getChildCount() - 1 ? 0 : margin;
                }
                child.setLayoutParams(params);
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void updateSummaryCards() {
        if (amountIn == null || amountOut == null || amountNet == null) {
            return;
        }
        amountIn.setText(Money.format(totalIncomeMinor));
        amountOut.setText(Money.format(totalExpenseMinor));
        long net = totalIncomeMinor - totalExpenseMinor;
        amountNet.setText(Money.signed(net, net >= 0));
        amountNet.setTextColor(ContextCompat.getColor(requireContext(),
                net >= 0 ? R.color.income : R.color.expense));

        boolean hasData = totalIncomeMinor != 0 || totalExpenseMinor != 0;
        summaryContainer.setVisibility(hasData ? View.VISIBLE : View.GONE);
    }

    private void updateEmptyState(boolean isEmpty) {
        if (isEmpty) {
            boolean hasFilters = type != null || categoryId != null || fromDate != null || toDate != null
                    || (searchInput.getText() != null
                    && !searchInput.getText().toString().trim().isEmpty());

            if (hasFilters) {
                emptyTitle.setText(R.string.no_transactions_match);
                emptyHint.setText(R.string.no_transactions_match_hint);
                emptyResetButton.setVisibility(View.VISIBLE);
            } else {
                emptyTitle.setText(R.string.no_transactions);
                emptyHint.setText(R.string.no_transactions_hint);
                emptyResetButton.setVisibility(View.GONE);
            }
        }
    }

    private void confirmDelete(Transaction transaction) {
        String userId = LocalAccount.userId(requireContext());
        final Context appContext = requireContext().getApplicationContext();
        UiUtils.confirm(requireContext(), getString(R.string.confirm_delete),
                getString(R.string.confirm_delete_message), getString(R.string.yes_delete),
                () -> AppExecutors.io().execute(() -> {
                    new TransactionRepository(appContext).delete(userId, transaction.id);
                    AppExecutors.main(() -> {
                        if (isAdded()) {
                            load();
                        }
                    });
                }));
    }
}
