package com.zunari.pocketledger.activities;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.zunari.pocketledger.R;
import com.zunari.pocketledger.utils.ArticleUrls;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Displays a single article in a security-hardened WebView.
 *
 * Security:
 * - JavaScript disabled
 * - File/content access disabled
 * - DOM storage, database, geolocation disabled
 * - Mixed content never allowed
 * - No zoom controls
 * - External http(s) links open in-page; mailto/tel/sms/geo open via system intent;
 *   all other external schemes are blocked.
 */
public class ArticleDetailActivity extends AppCompatActivity {

    public static final String EXTRA_ARTICLE_URL = "article_url";
    public static final String EXTRA_ARTICLE_TITLE = "article_title";
    public static final String EXTRA_ARTICLE_PUBLISHER = "article_publisher";

    private static final Set<String> EXTERNAL_SCHEMES = new HashSet<>(
            Arrays.asList("mailto", "tel", "sms", "geo"));

    private WebView webView;
    private ProgressBar progressBar;
    private View loadingState;
    private View errorState;
    private TextView errorMessage;
    private View retryButton;
    private View backButton;
    private TextView headerTitle;

    private String articleUrl;
    private boolean hasError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_article_detail);

        bindContent();
        configureWebView();
        configureBackNavigation();

        String url = getIntent().getStringExtra(EXTRA_ARTICLE_URL);
        articleUrl = url == null ? null : url.trim();
        loadArticle(articleUrl);
    }

    private void bindContent() {
        webView = findViewById(R.id.articleWebView);
        progressBar = findViewById(R.id.articleProgress);
        loadingState = findViewById(R.id.articleLoadingState);
        errorState = findViewById(R.id.articleErrorState);
        errorMessage = findViewById(R.id.articleErrorMessage);
        retryButton = findViewById(R.id.articleRetryButton);
        retryButton.setOnClickListener(v -> loadArticle(articleUrl));
        backButton = findViewById(R.id.articleBackButton);
        headerTitle = findViewById(R.id.articleHeaderTitle);
        backButton.setOnClickListener(v -> navigateBack());

        String title = getIntent().getStringExtra(EXTRA_ARTICLE_TITLE);
        if (title != null && !title.trim().isEmpty()) {
            headerTitle.setText(title.trim());
        }
    }

    private void configureWebView() {
        webView.setBackgroundColor(ContextCompat.getColor(this, R.color.background));

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setDomStorageEnabled(false);
        settings.setDatabaseEnabled(false);
        settings.setSaveFormData(false);
        settings.setGeolocationEnabled(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setSupportMultipleWindows(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        webView.setWebViewClient(new ArticleWebViewClient());
        webView.setWebChromeClient(new android.webkit.WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progressBar.setProgress(newProgress);
                progressBar.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }
        });
    }

    private void configureBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                navigateBack();
            }
        });
    }

    private void navigateBack() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            finish();
        }
    }

    private void loadArticle(String url) {
        hasError = false;
        errorState.setVisibility(View.GONE);
        webView.setVisibility(View.INVISIBLE);
        progressBar.setProgress(0);

        if (!ArticleUrls.isHttpUrl(url)) {
            showError(R.string.article_error_invalid_url, false);
            return;
        }

        loadingState.setVisibility(View.VISIBLE);
        progressBar.setVisibility(View.VISIBLE);
        webView.loadUrl(url);
    }

    private void showError(int messageRes, boolean retryable) {
        hasError = true;
        loadingState.setVisibility(View.GONE);
        progressBar.setVisibility(View.GONE);
        webView.setVisibility(View.INVISIBLE);
        errorState.setVisibility(View.VISIBLE);
        errorMessage.setText(messageRes);
        retryButton.setVisibility(retryable ? View.VISIBLE : View.GONE);
    }

    private final class ArticleWebViewClient extends WebViewClient {

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            String target = uri == null ? null : uri.toString();
            if (ArticleUrls.isHttpUrl(target)) {
                return false;
            }
            openExternalLink(target);
            return true;
        }

        @Override
        public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
            super.onPageStarted(view, url, favicon);
            if (hasError) {
                return;
            }
            errorState.setVisibility(View.GONE);
            loadingState.setVisibility(View.VISIBLE);
            progressBar.setProgress(0);
            progressBar.setVisibility(View.VISIBLE);
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
            if (hasError) {
                return;
            }
            loadingState.setVisibility(View.GONE);
            progressBar.setVisibility(View.GONE);
            webView.setVisibility(View.VISIBLE);
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request,
                                    WebResourceError error) {
            super.onReceivedError(view, request, error);
            if (request.isForMainFrame()) {
                showError(R.string.article_error_message, true);
            }
        }

        @Override
        public void onReceivedHttpError(WebView view, WebResourceRequest request,
                                        WebResourceResponse errorResponse) {
            super.onReceivedHttpError(view, request, errorResponse);
            if (request.isForMainFrame() && errorResponse.getStatusCode() >= 400) {
                showError(R.string.article_error_message, true);
            }
        }
    }

    private void openExternalLink(String target) {
        if (target == null || target.trim().isEmpty()) {
            Toast.makeText(this, R.string.article_link_unsupported, Toast.LENGTH_SHORT).show();
            return;
        }

        Uri uri;
        try {
            uri = Uri.parse(target);
        } catch (Exception e) {
            Toast.makeText(this, R.string.article_link_unsupported, Toast.LENGTH_SHORT).show();
            return;
        }

        String scheme = uri.getScheme();
        if (scheme == null || !EXTERNAL_SCHEMES.contains(scheme.toLowerCase(Locale.ROOT))) {
            Toast.makeText(this, R.string.article_link_unsupported, Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.article_link_unsupported, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onPause() {
        if (webView != null) {
            webView.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.onResume();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.setWebViewClient(new WebViewClient());
            webView.setWebChromeClient(null);
            webView.loadUrl("about:blank");
            webView.clearHistory();
            webView.removeAllViews();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
