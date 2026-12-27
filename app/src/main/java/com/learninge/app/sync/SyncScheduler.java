package com.learninge.app.sync;

import android.os.SystemClock;

import com.learninge.app.core.AppExecutors;
import com.learninge.app.core.SessionStore;
import com.learninge.app.data.remote.NetworkMonitor;
import com.learninge.app.data.repo.SyncRepository;

/**
 * Thời điểm đồng bộ tự động. App đang mở thì chạy ngay; app đã đóng thì giao cho WorkManager qua {@link SyncWork}.
 */
public class SyncScheduler {
    private static final long FOREGROUND_INTERVAL_MILLIS = 5 * 60 * 1_000;

    private final SyncManager manager;
    private final SyncRepository repository;
    private final SessionStore session;
    private final NetworkMonitor network;
    private final AppExecutors executors;
    private final Runnable contentUpdate;
    private final SyncWork work;
    private long lastForegroundAt;

    public SyncScheduler(SyncManager manager, SyncRepository repository, SessionStore session, NetworkMonitor network,
                         AppExecutors executors, Runnable contentUpdate, SyncWork work) {
        this.manager = manager;
        this.repository = repository;
        this.session = session;
        this.network = network;
        this.executors = executors;
        this.contentUpdate = contentUpdate;
        this.work = work;
    }

    /**
     * Từ đây tự đồng bộ mỗi khi có mạng lại.
     */
    public void start() {
        network.addOnAvailable(this::onNetworkAvailable);
    }

    /**
     * Ngay sau khi đăng nhập hoặc đăng ký.
     */
    public void onSignedIn() {
        requestIfOnline();
        ensurePeriodic();
    }

    /**
     * Mở app: nhiều nhất một lần mỗi 5 phút.
     */
    public void onForeground() {
        long now = SystemClock.elapsedRealtime();
        if (lastForegroundAt == 0 || now - lastForegroundAt >= FOREGROUND_INTERVAL_MILLIS) {
            lastForegroundAt = now;
            requestIfOnline();
            ensurePeriodic();
            if (canSync() && network.isOnline()) {
                executors.io().execute(contentUpdate);
            }
        }
    }

    /**
     * Rời app khi còn thay đổi chưa đẩy: WorkManager đẩy nốt khi có mạng, kể cả khi app đã đóng.
     */
    public void onBackground() {
        executors.io().execute(() -> {
            if (canSync() && repository.countPending(session.userId()) > 0) {
                work.enqueuePending();
            }
        });
    }

    /**
     * Sau phiên học, lượt quiz hoặc lượt thi.
     */
    public void onActivityFinished() {
        requestIfOnline();
    }

    /**
     * Nút "Đồng bộ ngay".
     */
    public void onManualRequest() {
        requestIfOnline();
    }

    private void onNetworkAvailable() {
        executors.io().execute(() -> {
            if (canSync() && repository.countPending(session.userId()) > 0) {
                manager.requestSync();
            }
        });
    }

    private void requestIfOnline() {
        if (canSync() && network.isOnline()) {
            manager.requestSync();
        }
    }

    private void ensurePeriodic() {
        if (canSync()) {
            executors.io().execute(work::ensurePeriodic);
        }
    }

    // Email chưa xác thực thì server từ chối Sync, gọi chỉ tốn mạng.
    private boolean canSync() {
        return session.isSignedIn() && !session.needsEmailVerification();
    }
}
