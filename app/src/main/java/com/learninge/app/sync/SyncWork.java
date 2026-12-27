package com.learninge.app.sync;

import android.content.Context;

import androidx.annotation.VisibleForTesting;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

/**
 * Đặt lịch đồng bộ nền bằng WorkManager: hệ thống giữ lịch kể cả khi app bị đóng hoặc máy khởi động lại, và chỉ chạy
 * khi có mạng.
 */
public class SyncWork {
    @VisibleForTesting
    static final String PENDING = "sync-pending";
    @VisibleForTesting
    static final String PERIODIC = "sync-periodic";

    private static final long PERIOD_HOURS = 6;
    private static final long BACKOFF_SECONDS = 30;

    private final Context context;

    public SyncWork(Context context) {
        this.context = context.getApplicationContext();
    }

    /**
     * Đẩy phần còn chờ ngay khi có mạng.
     */
    public void enqueuePending() {
        manager().enqueueUniqueWork(PENDING, ExistingWorkPolicy.KEEP,
                new OneTimeWorkRequest.Builder(SyncWorker.class)
                        .setConstraints(online().build())
                        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
                        .build());
    }

    /**
     * Kéo thay đổi của máy khác vài giờ một lần; đã có lịch thì giữ nguyên.
     */
    public void ensurePeriodic() {
        manager().enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
                new PeriodicWorkRequest.Builder(SyncWorker.class, PERIOD_HOURS, TimeUnit.HOURS)
                        // Người dùng vừa mở app nên lượt đầu không cần chạy ngay.
                        .setInitialDelay(PERIOD_HOURS, TimeUnit.HOURS)
                        .setConstraints(online().setRequiresBatteryNotLow(true).build())
                        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
                        .build());
    }

    /**
     * Không còn tài khoản để đồng bộ.
     */
    public void cancelPeriodic() {
        manager().cancelUniqueWork(PERIODIC);
    }

    private WorkManager manager() {
        return WorkManager.getInstance(context);
    }

    private static Constraints.Builder online() {
        return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED);
    }
}
