package com.learninge.app.data.dao;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.learninge.app.data.db.DatabaseHelper;
import com.learninge.app.data.db.DbContract;
import com.learninge.app.data.db.DbContract.Sync;
import com.learninge.app.data.model.Settings;
import com.learninge.app.domain.rules.StreakCalculator;

import java.util.Objects;

/**
 * Bảng {@code user_settings}.
 */
public final class SettingsDao {
    private static final String[] COLUMNS = {DbContract.Settings.LEVEL, DbContract.Settings.DAILY_GOAL,
            DbContract.Settings.REMINDER_ENABLED, DbContract.Settings.REMINDER_MINUTE};

    private final DatabaseHelper database;

    public SettingsDao(DatabaseHelper database) {
        this.database = database;
    }

    /**
     * Tạo cài đặt mặc định nếu chưa có. {@code updated_at = 0} để bản trên máy chủ luôn thắng khi kéo về.
     */
    public void insertDefaults(long userId) {
        ContentValues values = new ContentValues();
        values.put(DbContract.Settings.USER_ID, userId);
        values.put(Sync.UPDATED_AT, 0);
        database.getWritableDatabase().insertWithOnConflict(DbContract.Settings.TABLE, null, values,
                SQLiteDatabase.CONFLICT_IGNORE);
    }

    /**
     * Chuỗi ngày tính lại được từ nhật ký nên không đánh dấu chờ đẩy.
     */
    public void saveStreak(long userId, StreakCalculator.Streak streak) {
        ContentValues values = new ContentValues();
        values.put(DbContract.Settings.CURRENT_STREAK, streak.current);
        values.put(DbContract.Settings.LONGEST_STREAK, streak.longest);
        values.put(DbContract.Settings.LAST_STUDY_DATE,
                streak.lastStudyDate == null ? null : streak.lastStudyDate.toString());
        database.getWritableDatabase().update(DbContract.Settings.TABLE, values,
                DbContract.Settings.USER_ID + " = ?", new String[]{String.valueOf(userId)});
    }

    public void updatePreferences(long userId, String level, int dailyGoal, boolean reminderEnabled,
                                  int reminderMinute, long now) {
        insertDefaults(userId);
        ContentValues values = new ContentValues();
        values.put(DbContract.Settings.LEVEL, level);
        values.put(DbContract.Settings.DAILY_GOAL, dailyGoal);
        values.put(DbContract.Settings.REMINDER_ENABLED, reminderEnabled ? 1 : 0);
        values.put(DbContract.Settings.REMINDER_MINUTE, reminderMinute);
        String[] args = {String.valueOf(userId)};
        // Giờ/bật tắt nhắc là cài đặt riêng của máy, chỉ đánh dấu đồng bộ khi level/mục tiêu đổi.
        if (preferencesChanged(userId, level, dailyGoal)) {
            values.put(Sync.UPDATED_AT, now);
            values.put(Sync.DIRTY, 1);
        }
        database.getWritableDatabase().update(DbContract.Settings.TABLE, values,
                DbContract.Settings.USER_ID + " = ?", args);
    }

    private boolean preferencesChanged(long userId, String level, int dailyGoal) {
        String[] columns = {DbContract.Settings.LEVEL, DbContract.Settings.DAILY_GOAL};
        try (Cursor cursor = database.getReadableDatabase().query(DbContract.Settings.TABLE, columns,
                DbContract.Settings.USER_ID + " = ?", new String[]{String.valueOf(userId)},
                null, null, null)) {
            return !cursor.moveToFirst()
                    || !Objects.equals(level, cursor.getString(0))
                    || dailyGoal != cursor.getInt(1);
        }
    }

    public Settings find(long userId) {
        try (Cursor cursor = database.getReadableDatabase().query(DbContract.Settings.TABLE, COLUMNS,
                DbContract.Settings.USER_ID + " = ?", new String[]{String.valueOf(userId)}, null, null, null)) {
            return cursor.moveToFirst() ? new Settings(cursor.getString(0),
                    cursor.getInt(1), cursor.getInt(2) == 1, cursor.getInt(3)) : null;
        }
    }
}
