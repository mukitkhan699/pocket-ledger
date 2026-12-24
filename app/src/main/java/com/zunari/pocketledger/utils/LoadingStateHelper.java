package com.zunari.pocketledger.utils;

import android.view.View;

/**
 * Helper for managing loading state visibility on screens that perform
 * asynchronous work. Ensures controls are disabled during loading and
 * restored after completion or failure.
 */
public class LoadingStateHelper {

    private final View contentView;
    private final View loadingView;

    public LoadingStateHelper(View contentView, View loadingView) {
        this.contentView = contentView;
        this.loadingView = loadingView;
    }

    public void showLoading() {
        if (contentView != null) contentView.setVisibility(View.GONE);
        if (loadingView != null) loadingView.setVisibility(View.VISIBLE);
    }

    public void hideLoading() {
        if (loadingView != null) loadingView.setVisibility(View.GONE);
        if (contentView != null) contentView.setVisibility(View.VISIBLE);
    }

    public boolean isLoading() {
        return loadingView != null && loadingView.getVisibility() == View.VISIBLE;
    }
}
