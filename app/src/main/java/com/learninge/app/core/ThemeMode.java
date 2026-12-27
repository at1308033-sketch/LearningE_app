package com.learninge.app.core;

import androidx.annotation.Nullable;

/**
 * Giao diện người dùng chọn. {@code key} được lưu trên máy nên không đổi.
 */
public enum ThemeMode {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    private final String key;

    ThemeMode(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }

    /**
     * Chưa chọn hoặc giá trị lạ thì theo hệ thống.
     */
    public static ThemeMode fromKey(@Nullable String key) {
        for (ThemeMode mode : values()) {
            if (mode.key.equals(key)) {
                return mode;
            }
        }
        return SYSTEM;
    }
}
