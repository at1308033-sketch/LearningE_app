package com.learninge.app.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.StrictMode;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Lưu và áp dụng giao diện sáng/tối. Thuộc về máy chứ không thuộc tài khoản nên đăng xuất vẫn giữ.
 */
public final class ThemeStore {
    private static final String FILE = "appearance";
    private static final String KEY_THEME = "theme";

    private ThemeStore() {
    }

    public static ThemeMode current(Context context) {
        // Phải biết giao diện trước khi vẽ màn đầu tiên nên chấp nhận đọc một tệp nhỏ trên luồng giao diện.
        StrictMode.ThreadPolicy old = StrictMode.allowThreadDiskReads();
        try {
            return ThemeMode.fromKey(prefs(context).getString(KEY_THEME, null));
        } finally {
            StrictMode.setThreadPolicy(old);
        }
    }

    /**
     * Gọi trong Application.onCreate, trước khi có Activity.
     */
    public static void applySaved(Context context) {
        apply(current(context));
    }

    /**
     * Lưu rồi đổi ngay; AppCompat tự dựng lại Activity đang mở.
     */
    public static void select(Context context, ThemeMode mode) {
        prefs(context).edit().putString(KEY_THEME, mode.key()).apply();
        apply(mode);
    }

    private static void apply(ThemeMode mode) {
        switch (mode) {
            case SYSTEM -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
            case LIGHT -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
            case DARK -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
