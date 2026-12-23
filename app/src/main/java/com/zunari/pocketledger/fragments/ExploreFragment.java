package com.zunari.pocketledger.fragments;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.zunari.pocketledger.R;
import com.zunari.pocketledger.adapters.InsightAdapter;
import com.zunari.pocketledger.models.ExploreItem;
import com.zunari.pocketledger.utils.ExploreContent;

import java.util.ArrayList;
import java.util.List;

public class ExploreFragment extends Fragment {

    private static final int SEARCH_DEBOUNCE_MS = 300;

    private static final String[] CATEGORY_IDS = {
            "for_you", "budgeting", "saving", "loans", "food", "reports"
    };

    private static final int[] CATEGORY_LABELS = {
            R.string.explore_category_for_you,
            R.string.explore_category_budgeting,
            R.string.explore_category_saving,
            R.string.explore_category_loans,
            R.string.explore_category_food,
            R.string.explore_category_reports
    };

    private View rootView;
    private EditText searchInput;
    private View loadingState;
    private View noContentState;
    private View noSearchResultsState;
    private RecyclerView insightList;
    private LinearLayout categoryTabs;
    private final List<TextView> categoryTabLabels = new ArrayList<>();
    private Button noSearchResultsClearButton;
    private ImageButton searchButton;
    private ImageButton refreshButton;

    private InsightAdapter adapter;
    private String currentCategory = "for_you";
    private String currentQuery = "";
    private boolean isRefreshing = false;
    private int searchSequence = 0;
    private int feedSequence = 0;
    private int viewGeneration = 0;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        rootView = inflater.inflate(R.layout.fragment_explore, container, false);
        viewGeneration++;
        adapter = new InsightAdapter(this::onInsightClick);

        bindViews();
        setupCategoryTabs();
        setupListeners();
        setupRecyclerView();
        loadCurrentFeed();

        return rootView;
    }

    @Override
    public void onDestroyView() {
        viewGeneration++;
        isRefreshing = false;
        searchSequence++;
        feedSequence++;
        mainHandler.removeCallbacks(pendingSearch);
        pendingSearch = null;
        super.onDestroyView();
    }

    private void bindViews() {
        searchInput = rootView.findViewById(R.id.searchInput);
        loadingState = rootView.findViewById(R.id.loadingState);
        noContentState = rootView.findViewById(R.id.noContentState);
        noSearchResultsState = rootView.findViewById(R.id.noSearchResultsState);
        insightList = rootView.findViewById(R.id.insightList);
        categoryTabs = rootView.findViewById(R.id.categoryTabs);
        noSearchResultsClearButton = rootView.findViewById(R.id.noSearchResultsClearButton);
        searchButton = rootView.findViewById(R.id.searchButton);
        refreshButton = rootView.findViewById(R.id.refreshButton);
    }

    private void setupCategoryTabs() {
        for (int i = 0; i < CATEGORY_IDS.length; i++) {
            TextView tab = new TextView(requireContext());
            tab.setText(CATEGORY_LABELS[i]);
            tab.setTextSize(14f);
            tab.setGravity(Gravity.CENTER);
            tab.setIncludeFontPadding(false);
            tab.setMinHeight(dp(48));
            tab.setPadding(dp(4), dp(6), dp(4), dp(8));
            tab.setBackgroundResource(R.drawable.bg_explore_category_tab);
            tab.setTextColor(ContextCompat.getColorStateList(requireContext(),
                    R.color.explore_category_tab));
            tab.setClickable(true);
            tab.setFocusable(true);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.setMarginEnd(dp(24));
            tab.setLayoutParams(params);
            final String categoryId = CATEGORY_IDS[i];
            tab.setOnClickListener(v -> selectCategory(categoryId));
            categoryTabs.addView(tab);
            categoryTabLabels.add(tab);
        }
        updateCategoryTabs();
    }

    private void selectCategory(String categoryId) {
        if (categoryId.equals(currentCategory)) {
            updateCategoryTabs();
            return;
        }
        currentCategory = categoryId;
        currentQuery = "";
        mainHandler.removeCallbacks(pendingSearch);
        pendingSearch = null;
        searchSequence++;
        if (searchInput != null) {
            searchInput.setText("");
            searchInput.setVisibility(View.GONE);
        }
        updateCategoryTabs();
        loadCurrentFeed();
    }

    private void updateCategoryTabs() {
        for (int i = 0; i < categoryTabLabels.size(); i++) {
            TextView tab = categoryTabLabels.get(i);
            boolean selected = CATEGORY_IDS[i].equals(currentCategory);
            tab.setSelected(selected);
            tab.setTypeface(null, selected ? android.graphics.Typeface.BOLD
                    : android.graphics.Typeface.NORMAL);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void setupListeners() {
        searchButton.setOnClickListener(v -> toggleSearch());
        refreshButton.setOnClickListener(v -> performRefresh());

        noSearchResultsClearButton.setOnClickListener(v -> {
            currentQuery = "";
            if (searchInput != null) {
                searchInput.setText("");
            }
            loadCurrentFeed();
        });

        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            String query = searchInput.getText() != null
                    ? searchInput.getText().toString().trim()
                    : "";
            performSearch(query);
            return true;
        });
    }

    private void toggleSearch() {
        boolean visible = searchInput.getVisibility() == View.VISIBLE;
        if (visible) {
            searchInput.setVisibility(View.GONE);
            currentQuery = "";
            mainHandler.removeCallbacks(pendingSearch);
            pendingSearch = null;
            searchSequence++;
            loadCurrentFeed();
        } else {
            searchInput.setVisibility(View.VISIBLE);
            searchInput.requestFocus();
        }
    }

    private void setupRecyclerView() {
        insightList.setLayoutManager(new LinearLayoutManager(requireContext()));
        insightList.setAdapter(adapter);
    }

    private void loadCurrentFeed() {
        if (!isAdded() || rootView == null) {
            return;
        }
        final int generation = ++feedSequence;
        final int viewGen = viewGeneration;
        final String category = currentCategory;
        final String query = currentQuery;
        showLoading(true);
        updateCategoryTabs();

        mainHandler.post(() -> {
            if (!isAdded() || viewGen != viewGeneration || generation != feedSequence) {
                return;
            }
            List<ExploreItem> items;
            if (TextUtils.isEmpty(query)) {
                items = ExploreContent.itemsByCategory(category);
            } else {
                items = ExploreContent.search(query);
            }
            showLoading(false);
            displayItems(items);
        });
    }

    private void performSearch(String query) {
        currentQuery = query;
        mainHandler.removeCallbacks(pendingSearch);
        final int currentSearch = ++searchSequence;
        final int viewGen = viewGeneration;
        pendingSearch = () -> {
            if (!isAdded() || viewGen != viewGeneration) {
                return;
            }
            showLoading(true);
            mainHandler.post(() -> {
                if (!isAdded() || viewGen != viewGeneration) {
                    return;
                }
                if (currentSearch != searchSequence) {
                    return; // stale result
                }
                showLoading(false);
                displayItems(ExploreContent.search(query));
            });
        };
        mainHandler.postDelayed(pendingSearch, SEARCH_DEBOUNCE_MS);
    }

    private void performRefresh() {
        if (isRefreshing || !isAdded()) {
            return;
        }
        isRefreshing = true;
        refreshButton.setEnabled(false);
        showLoading(true);

        final int viewGen = viewGeneration;
        final int generation = ++feedSequence;
        mainHandler.postDelayed(() -> {
            isRefreshing = false;
            if (!isAdded() || viewGen != viewGeneration || generation != feedSequence) {
                return;
            }
            refreshButton.setEnabled(true);
            showLoading(false);
            loadCurrentFeed();
        }, 400);
    }

    private void displayItems(List<ExploreItem> items) {
        if (!isAdded()) {
            return;
        }

        if (items == null || items.isEmpty()) {
            adapter.clear();
            adapter.notifyDataSetChanged();
            if (!TextUtils.isEmpty(currentQuery)) {
                showState(noSearchResultsState);
            } else {
                showState(noContentState);
            }
            return;
        }

        showState(insightList);
        adapter.setItems(items);
        adapter.notifyDataSetChanged();
    }

    private void showLoading(boolean loading) {
        if (!isAdded()) {
            return;
        }
        if (loading) {
            noContentState.setVisibility(View.GONE);
            noSearchResultsState.setVisibility(View.GONE);
            insightList.setVisibility(View.GONE);
        }
        loadingState.setVisibility(loading ? View.VISIBLE : View.GONE);
        refreshButton.setEnabled(!loading && !isRefreshing);
    }

    private void showState(View stateView) {
        noContentState.setVisibility(View.GONE);
        noSearchResultsState.setVisibility(View.GONE);
        insightList.setVisibility(View.GONE);
        loadingState.setVisibility(View.GONE);
        stateView.setVisibility(View.VISIBLE);
    }

    private void onInsightClick(ExploreItem item) {
        if (item == null || !isAdded()) {
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle(item.title)
                .setMessage(item.body)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }
}
