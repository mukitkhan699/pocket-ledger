package com.zunari.pocketledger.fragments;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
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
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.zunari.pocketledger.R;
import com.zunari.pocketledger.activities.ArticleDetailActivity;
import com.zunari.pocketledger.adapters.ArticleAdapter;
import com.zunari.pocketledger.database.NewsDatabaseHelper;
import com.zunari.pocketledger.models.Article;
import com.zunari.pocketledger.network.NetworkMonitor;
import com.zunari.pocketledger.repositories.ArticleRepository;
import com.zunari.pocketledger.utils.AppExecutors;
import com.zunari.pocketledger.utils.ArticleUrls;
import com.zunari.pocketledger.utils.Constants;

import java.util.ArrayList;
import java.util.List;

/**
 * Explore screen: local-first news and article discovery. Articles are fetched
 * only from publishers the user has explicitly enabled, cached in a separate
 * SQLite database ({@code pocket_ledger_news.db}), and read from that cache
 * for display. No network request is made before the user enables at least one
 * publisher. No cloud authentication, no cloud synchronization.
 */
public class ExploreFragment extends Fragment
        implements ArticleAdapter.Listener, PublisherPickerSheet.Listener {

    private static final int SEARCH_DEBOUNCE_MS = 300;

    private static final String[] CATEGORY_IDS = {
            "for_you", "bangladesh", "economy", "business", "world",
            "markets", "technology", "money"
    };

    private static final int[] CATEGORY_LABELS = {
            R.string.explore_category_for_you,
            R.string.explore_category_bangladesh,
            R.string.explore_category_economy,
            R.string.explore_category_business,
            R.string.explore_category_world,
            R.string.explore_category_markets,
            R.string.explore_category_technology,
            R.string.explore_category_money
    };

    private View rootView;
    private EditText searchInput;
    private TextView offlineIndicator;
    private View loadingState;
    private View noPublishersState;
    private View noArticlesState;
    private View emptyCategoryState;
    private View noSearchResultsState;
    private RecyclerView articleList;
    private LinearLayout categoryTabs;
    private final List<TextView> categoryTabLabels = new ArrayList<>();
    private Button noArticlesRefreshButton;
    private Button noSearchResultsClearButton;
    private MaterialButton choosePublishersButton;
    private ImageButton searchButton;
    private ImageButton refreshButton;
    private ImageButton publishersButton;

    private ArticleAdapter adapter;
    private ArticleRepository repository;
    private String currentCategory = "for_you";
    private String currentQuery = "";
    private boolean isRefreshing = false;
    private int searchSequence = 0;
    private int feedSequence = 0;
    private int viewGeneration = 0;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;
    private BroadcastReceiver newsReceiver;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        rootView = inflater.inflate(R.layout.fragment_explore, container, false);
        viewGeneration++;
        repository = ArticleRepository.get(requireContext());
        adapter = new ArticleAdapter(requireContext(), this);

        bindViews();
        setupCategoryTabs();
        setupListeners();
        setupRecyclerView();

        loadCurrentFeed();

        return rootView;
    }

    @Override
    public void onStart() {
        super.onStart();
        newsReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent != null
                        && Constants.ACTION_NEWS_UPDATED.equals(intent.getAction())
                        && isAdded() && !isRefreshing) {
                    loadCurrentFeed();
                }
            }
        };
        ContextCompat.registerReceiver(requireContext(), newsReceiver,
                new IntentFilter(Constants.ACTION_NEWS_UPDATED),
                ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @Override
    public void onStop() {
        Context context = getContext();
        if (context != null && newsReceiver != null) {
            context.unregisterReceiver(newsReceiver);
        }
        newsReceiver = null;
        super.onStop();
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
        offlineIndicator = rootView.findViewById(R.id.offlineIndicator);
        loadingState = rootView.findViewById(R.id.loadingState);
        noPublishersState = rootView.findViewById(R.id.noPublishersState);
        noArticlesState = rootView.findViewById(R.id.noArticlesState);
        emptyCategoryState = rootView.findViewById(R.id.emptyCategoryState);
        noSearchResultsState = rootView.findViewById(R.id.noSearchResultsState);
        articleList = rootView.findViewById(R.id.articleList);
        categoryTabs = rootView.findViewById(R.id.categoryTabs);
        noArticlesRefreshButton = rootView.findViewById(R.id.noArticlesRefreshButton);
        noSearchResultsClearButton = rootView.findViewById(R.id.noSearchResultsClearButton);
        choosePublishersButton = rootView.findViewById(R.id.choosePublishersButton);
        searchButton = rootView.findViewById(R.id.searchButton);
        refreshButton = rootView.findViewById(R.id.refreshButton);
        publishersButton = rootView.findViewById(R.id.publishersButton);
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
            tab.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void setupListeners() {
        searchButton.setOnClickListener(v -> toggleSearch());
        refreshButton.setOnClickListener(v -> performRefresh());
        publishersButton.setOnClickListener(v -> openPublisherPicker());
        choosePublishersButton.setOnClickListener(v -> openPublisherPicker());

        noArticlesRefreshButton.setOnClickListener(v -> performRefresh());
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

    private void openPublisherPicker() {
        if (!isAdded()) {
            return;
        }
        new PublisherPickerSheet()
                .show(getChildFragmentManager(), "publisher_picker");
    }

    @Override
    public void onPublishersChanged() {
        if (isAdded()) {
            loadCurrentFeed();
        }
    }

    private void setupRecyclerView() {
        articleList.setLayoutManager(new LinearLayoutManager(requireContext()));
        articleList.setAdapter(adapter);
    }

    private void loadCurrentFeed() {
        if (!isAdded() || rootView == null) {
            return;
        }
        final int generation = ++feedSequence;
        final int viewGen = viewGeneration;
        final String category = currentCategory;
        final String query = currentQuery;
        final Context appContext = requireContext().getApplicationContext();
        showLoading(true);
        updateCategoryTabs();

        AppExecutors.io().execute(() -> {
            List<Article> articles;
            if (TextUtils.isEmpty(query)) {
                if ("for_you".equals(category)) {
                    articles = repository.getCachedArticles(100);
                } else {
                    articles = repository.getArticlesByCategory(category, 100);
                }
            } else {
                articles = repository.searchCachedArticles(query, 100);
            }

            final List<Article> finalArticles = articles;
            final boolean isOnline = NetworkMonitor.isOnline(appContext);

            AppExecutors.main(() -> {
                if (!isAdded() || viewGen != viewGeneration || generation != feedSequence) {
                    return;
                }
                showLoading(false);
                updateOfflineIndicator(isOnline);
                displayArticles(finalArticles);
            });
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
            final Context appContext = requireContext().getApplicationContext();
            showLoading(true);

            AppExecutors.io().execute(() -> {
                List<Article> articles = repository.searchCachedArticles(query, 100);
                final boolean isOnline = NetworkMonitor.isOnline(appContext);

                AppExecutors.main(() -> {
                    if (!isAdded() || viewGen != viewGeneration) {
                        return;
                    }
                    if (currentSearch != searchSequence) {
                        return; // stale result
                    }
                    showLoading(false);
                    updateOfflineIndicator(isOnline);
                    displayArticles(articles);
                });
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
        final Context appContext = requireContext().getApplicationContext();
        final boolean hadArticles = adapter.getItemCount() > 0;
        AppExecutors.io().execute(() -> {
            ArticleRepository.RefreshResult result = repository.refresh();
            final boolean isOnline = NetworkMonitor.isOnline(appContext);

            AppExecutors.main(() -> {
                isRefreshing = false;
                if (!isAdded() || viewGen != viewGeneration) {
                    return;
                }
                refreshButton.setEnabled(true);
                showLoading(false);
                updateOfflineIndicator(isOnline);

                if (result.hasFailures() && !hadArticles && result.articlesInserted == 0) {
                    // Complete failure with no cached content
                    showState(noArticlesState);
                } else {
                    loadCurrentFeed();
                }
            });
        });
    }

    private void displayArticles(List<Article> articles) {
        if (!isAdded()) {
            return;
        }

        boolean hasPublishers = !repository.getEnabledSources().isEmpty();
        if (!hasPublishers) {
            showState(noPublishersState);
            adapter.clear();
            return;
        }

        if (articles == null || articles.isEmpty()) {
            adapter.clear();
            if (!TextUtils.isEmpty(currentQuery)) {
                showState(noSearchResultsState);
            } else if ("for_you".equals(currentCategory)) {
                showState(noArticlesState);
            } else {
                showState(emptyCategoryState);
            }
            return;
        }

        showState(articleList);
        adapter.setItems(articles);
    }

    private void showLoading(boolean loading) {
        if (!isAdded()) {
            return;
        }
        if (loading) {
            noPublishersState.setVisibility(View.GONE);
            noArticlesState.setVisibility(View.GONE);
            emptyCategoryState.setVisibility(View.GONE);
            noSearchResultsState.setVisibility(View.GONE);
            articleList.setVisibility(View.GONE);
        }
        loadingState.setVisibility(loading ? View.VISIBLE : View.GONE);
        refreshButton.setEnabled(!loading && !isRefreshing);
    }

    private void updateOfflineIndicator(boolean online) {
        if (!isAdded()) {
            return;
        }
        offlineIndicator.setVisibility(online ? View.GONE : View.VISIBLE);
    }

    private void showState(View stateView) {
        noPublishersState.setVisibility(View.GONE);
        noArticlesState.setVisibility(View.GONE);
        emptyCategoryState.setVisibility(View.GONE);
        noSearchResultsState.setVisibility(View.GONE);
        articleList.setVisibility(View.GONE);
        loadingState.setVisibility(View.GONE);
        stateView.setVisibility(View.VISIBLE);
    }

    @Override
    public void onArticleClick(Article article) {
        if (article == null || !isAdded()) {
            return;
        }
        String url = article.articleUrl == null ? null : article.articleUrl.trim();
        if (!ArticleUrls.isHttpUrl(url)) {
            Toast.makeText(requireContext(), R.string.article_error_invalid_url,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(requireContext(), ArticleDetailActivity.class);
        intent.putExtra(ArticleDetailActivity.EXTRA_ARTICLE_URL, url);
        intent.putExtra(ArticleDetailActivity.EXTRA_ARTICLE_TITLE, article.title);
        intent.putExtra(ArticleDetailActivity.EXTRA_ARTICLE_PUBLISHER, article.sourceName);
        startActivity(intent);
    }
}
