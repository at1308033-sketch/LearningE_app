package com.learninge.app.data.repo;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/**
 * Nguồn dữ liệu phiên âm IPA offline đọc từ {@code assets/ipa_dict.csv} (định dạng {@code word\tipa})
 * trên luồng nền và cache vào {@link ConcurrentHashMap} để tra cứu O(1).
 */
public class AssetPhoneticDataSource {
    private static final String ASSET_FILE = "ipa_dict.csv";

    @FunctionalInterface
    public interface StreamOpener {
        @NonNull
        InputStream open() throws IOException;
    }

    private final StreamOpener streamOpener;
    private final ConcurrentHashMap<String, String> cache = new ConcurrentHashMap<>();
    private final Object loadLock = new Object();
    private volatile boolean loaded;
    private volatile boolean preloadStarted;

    public AssetPhoneticDataSource(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        this.streamOpener = () -> appContext.getAssets().open(ASSET_FILE);
    }

    @VisibleForTesting
    public AssetPhoneticDataSource(@NonNull StreamOpener streamOpener) {
        this.streamOpener = streamOpener;
    }

    /**
     * Nạp sẵn từ điển trên luồng nền nếu chưa nạp. Gọi nhiều lần là an toàn.
     */
    public void preloadAsync(@NonNull Executor backgroundExecutor) {
        if (loaded || preloadStarted) {
            return;
        }
        preloadStarted = true;
        backgroundExecutor.execute(this::ensureLoaded);
    }

    /**
     * Tra cứu phiên âm IPA theo từ tiếng Anh. Cần gọi từ luồng nền ở lần đầu nếu chưa preload.
     */
    @Nullable
    public String find(@Nullable String rawWord) {
        if (rawWord == null) {
            return null;
        }
        String key = rawWord.trim().toLowerCase(Locale.ROOT);
        if (key.isEmpty()) {
            return null;
        }
        ensureLoaded();
        return cache.get(key);
    }

    @VisibleForTesting
    int size() {
        ensureLoaded();
        return cache.size();
    }

    private void ensureLoaded() {
        if (loaded) {
            return;
        }
        synchronized (loadLock) {
            if (loaded) {
                return;
            }
            try (InputStream stream = streamOpener.open();
                 BufferedReader reader = new BufferedReader(
                         new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    int tabIndex = line.indexOf('\t');
                    if (tabIndex <= 0 || tabIndex >= line.length() - 1) {
                        continue;
                    }
                    String word = line.substring(0, tabIndex).trim().toLowerCase(Locale.ROOT);
                    String ipa = line.substring(tabIndex + 1).trim();
                    if (!word.isEmpty() && !ipa.isEmpty()) {
                        cache.putIfAbsent(word, ipa);
                    }
                }
            } catch (IOException ignored) {
                // Từ điển asset lỗi/thiếu không làm sập luồng nhập từ.
            } finally {
                loaded = true;
            }
        }
    }
}
