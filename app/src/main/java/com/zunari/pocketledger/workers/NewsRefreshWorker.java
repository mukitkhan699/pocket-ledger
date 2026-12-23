package com.zunari.pocketledger.workers;

import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.zunari.pocketledger.repositories.ArticleRepository;
import com.zunari.pocketledger.utils.Constants;

/**
 * WorkManager worker that refreshes all enabled publisher feeds. Runs only
 * when the network is available (constrained by NewsScheduler). Returns
 * success on partial success so WorkManager does not retry excessively;
 * per-source failures are tracked in the database.
 */
public class NewsRefreshWorker extends Worker {

    public NewsRefreshWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        try {
            ArticleRepository repo = ArticleRepository.get(context);
            ArticleRepository.RefreshResult result = repo.refresh();

            if (result.success) {
                return Result.success();
            }
            if (result.hasFailures()) {
                // Partial success: some sources succeeded, some failed.
                // Return success so WorkManager doesn't retry excessively;
                // failures are tracked per-source in the database.
                return Result.success();
            }
            return Result.failure();
        } finally {
            Intent intent = new Intent(Constants.ACTION_NEWS_UPDATED);
            intent.setPackage(context.getPackageName());
            context.sendBroadcast(intent);
        }
    }
}
