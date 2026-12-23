package com.pocketledger.workers;

import android.content.Context;

import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.pocketledger.utils.Constants;

import java.util.concurrent.TimeUnit;

public final class WorkerScheduler {

    private WorkerScheduler() {
    }

    public static void scheduleAll(Context context) {
        scheduleSync(context);
    }

    public static void scheduleSync(Context context) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                SyncWorker.class, 15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .addTag(Constants.WORK_SYNC)
                .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                Constants.WORK_SYNC, ExistingPeriodicWorkPolicy.KEEP, request);
    }

    public static void cancelSync(Context context) {
        WorkManager.getInstance(context).cancelUniqueWork(Constants.WORK_SYNC);
        WorkManager.getInstance(context).cancelUniqueWork(Constants.WORK_SYNC + "-now");
    }

    public static void requestImmediateSync(Context context) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setConstraints(constraints)
                .addTag(Constants.WORK_SYNC + "-now")
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(
                Constants.WORK_SYNC + "-now", ExistingWorkPolicy.REPLACE, request);
    }
}
