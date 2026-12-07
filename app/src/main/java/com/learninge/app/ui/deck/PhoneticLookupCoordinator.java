package com.learninge.app.ui.deck;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * Điều phối tra cứu phiên âm IPA ở màn Thêm/Sửa từ:
 * debounce 380 ms, lọc đầu vào và dùng request token để bỏ kết quả cũ (stale).
 * Thuần Java để unit test không cần Android framework.
 */
final class PhoneticLookupCoordinator {
    static final long DEBOUNCE_MS = 380L;
    static final int MAX_TERM_LENGTH = 45;

    private static final Pattern VALID_ENGLISH_TERM =
            Pattern.compile("^[a-zA-Z]+(?:[-'][a-zA-Z]+)*$");

    interface Scheduler {
        void postDelayed(Runnable task, long delayMillis);

        void remove(Runnable task);
    }

    interface Callback {
        void onResult(@Nullable String phonetic);
    }

    interface LookupRunner {
        void lookup(@NonNull String normalizedWord, @NonNull Callback callback);
    }

    interface ResultSink {
        void onPhonetic(@NonNull String phonetic);
    }

    private final Scheduler scheduler;
    private final LookupRunner runner;
    private final ResultSink sink;
    private final AtomicLong latestToken = new AtomicLong(0L);

    @Nullable
    private Runnable pendingTask;
    private volatile boolean enabled = true;

    PhoneticLookupCoordinator(
            @NonNull Scheduler scheduler,
            @NonNull LookupRunner runner,
            @NonNull ResultSink sink) {
        this.scheduler = scheduler;
        this.runner = runner;
        this.sink = sink;
    }

    void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            cancelPending();
            latestToken.incrementAndGet();
        }
    }

    void onTermChanged(@Nullable String rawTerm) {
        cancelPending();
        long token = latestToken.incrementAndGet();
        if (!enabled) {
            return;
        }
        String normalized = normalizeValidTerm(rawTerm);
        if (normalized == null) {
            return;
        }
        Runnable task = () -> {
            if (!enabled || token != latestToken.get()) {
                return;
            }
            runner.lookup(normalized, phonetic -> {
                if (!enabled || token != latestToken.get()) {
                    return;
                }
                sink.onPhonetic(phonetic == null ? "" : phonetic.trim());
            });
        };
        pendingTask = task;
        scheduler.postDelayed(task, DEBOUNCE_MS);
    }

    void clear() {
        enabled = false;
        cancelPending();
        latestToken.incrementAndGet();
    }

    @Nullable
    static String normalizeValidTerm(@Nullable String rawTerm) {
        if (rawTerm == null) {
            return null;
        }
        String trimmed = rawTerm.trim().replace('\u2019', '\'');
        if (trimmed.isEmpty() || trimmed.length() > MAX_TERM_LENGTH) {
            return null;
        }
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isWhitespace(trimmed.charAt(i))) {
                return null;
            }
        }
        if (!VALID_ENGLISH_TERM.matcher(trimmed).matches()) {
            return null;
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    private void cancelPending() {
        if (pendingTask != null) {
            scheduler.remove(pendingTask);
            pendingTask = null;
        }
    }
}
