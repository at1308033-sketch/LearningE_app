package com.learninge.app.sync;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.learninge.app.LearningEApp;
import com.learninge.app.core.ErrorCode;
import com.learninge.app.core.ServiceLocator;
import com.learninge.app.core.SessionStore;

/**
 * Một lượt đồng bộ khi app không mở. Dùng chung {@link SyncManager} với app nên không bao giờ chạy chồng.
 */
public class SyncWorker extends Worker {
    private static final int MAX_ATTEMPTS = 5;

    public SyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        ServiceLocator services = LearningEApp.services(getApplicationContext());
        SessionStore session = services.sessionStore();
        if (!session.isSignedIn()) {
            services.syncWork().cancelPeriodic();
            return Result.success();
        }
        if (session.needsEmailVerification()) {
            return Result.success();
        }
        // App vừa cập nhật mà chưa mở: nạp nội dung mới trước, không thì tiến độ của từ mới bị bỏ qua khi kéo về.
        com.learninge.app.core.Result<Void> synced = services.executors()
                .write(() -> services.seedLoader().loadIfNeeded(services.installStamp()));
        if (synced.isOk()) {
            synced = services.syncManager().syncNow();
        }
        boolean shouldRetry = synced.isOk()
                ? services.syncRepository().countPending(session.userId()) > 0
                : isTemporary(synced.error);
        // Hết lượt thử thì thôi: lịch định kỳ hoặc lần mở app sau sẽ đồng bộ tiếp.
        return shouldRetry && getRunAttemptCount() + 1 < MAX_ATTEMPTS
                ? Result.retry()
                : Result.success();
    }

    /**
     * Lỗi tự hết sau một lúc; các lỗi khác (phiên hết hạn, cần cập nhật app) thử lại cũng vô ích.
     */
    @VisibleForTesting
    static boolean isTemporary(ErrorCode error) {
        return switch (error) {
            case NETWORK_OFFLINE, NETWORK_TIMEOUT, SERVER_UNAVAILABLE, RATE_LIMITED, IO -> true;
            default -> false;
        };
    }
}
