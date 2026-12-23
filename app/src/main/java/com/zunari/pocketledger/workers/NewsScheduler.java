package com.zunari.pocketledger.workers;

import android.content.Context;

import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.zunari.pocketledger.utils.Constants;

import java.util.concurrent.TimeUnit;

/**
 * Schedules news feed refreshes via WorkManager.
 *
 * - scheduleNews(): periodic refresh every 6 hours, requires network.
 * - refreshNow(): one-shot refresh, triggered when the user enables a publisher.
 * - cancelNews(): cancels all news work.
 *
 * All news work requires network connectivity and only fetches from
 * user-enabled sources.
 */
public final class NewsScheduler {

    private NewsScheduler() {
    }

    public static void scheduleNews(Context context) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                NewsRefreshWorker.class, 6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .addTag(Constants.WORK_NEWS)
                .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                Constants.WORK_NEWS, ExistingPeriodicWorkPolicy.UPDATE, request);
    }

    public static void refreshNow(Context context) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(NewsRefreshWorker.class)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .addTag(Constants.WORK_NEWS_NOW)
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(
                Constants.WORK_NEWS_NOW, ExistingWorkPolicy.REPLACE, request);
    }

    public static void cancelNews(Context context) {
        WorkManager.getInstance(context).cancelUniqueWork(Constants.WORK_NEWS);
        WorkManager.getInstance(context).cancelUniqueWork(Constants.WORK_NEWS_NOW);
    }
}
