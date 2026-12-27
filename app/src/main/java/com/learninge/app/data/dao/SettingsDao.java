package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import com.learninge.app.data.entity.SettingsEntity;
import com.learninge.app.data.model.Settings;
import com.learninge.app.domain.rules.StreakCalculator;

/**
 * Bảng {@code user_settings}.
 */
@Dao
public abstract class SettingsDao {

    /**
     * Tạo cài đặt mặc định nếu chưa có. {@code updated_at = 0} để bản trên máy chủ luôn thắng khi kéo về.
     */
    public void insertDefaults(long userId) {
        SettingsEntity settings = new SettingsEntity();
        settings.userId = userId;
        insertIfAbsent(settings);
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract void insertIfAbsent(SettingsEntity settings);

    /**
     * Chuỗi ngày tính lại được từ nhật ký nên không đánh dấu chờ đẩy.
     */
    public void saveStreak(long userId, StreakCalculator.Streak streak) {
        updateStreak(userId, streak.current, streak.longest,
                streak.lastStudyDate == null ? null : streak.lastStudyDate.toString());
    }

    @Query("UPDATE user_settings SET current_streak = :current, longest_streak = :longest, "
            + "last_study_date = :lastStudyDate WHERE user_id = :userId")
    abstract void updateStreak(long userId, int current, int longest, String lastStudyDate);

    /**
     * Giờ/bật tắt nhắc là cài đặt riêng của máy, chỉ đánh dấu đồng bộ khi level/mục tiêu đổi.
     */
    @Transaction
    public void updatePreferences(long userId, String level, int dailyGoal, boolean reminderEnabled,
                                  int reminderMinute, long now) {
        insertDefaults(userId);
        updateReminder(userId, reminderEnabled, reminderMinute);
        updateGoal(userId, level, dailyGoal, now);
    }

    @Query("UPDATE user_settings SET reminder_enabled = :isEnabled, reminder_minute = :minute WHERE user_id = :userId")
    abstract void updateReminder(long userId, boolean isEnabled, int minute);

    @Query("UPDATE user_settings SET level = :level, daily_goal = :dailyGoal, updated_at = :now, dirty = 1 "
            + "WHERE user_id = :userId AND (level <> :level OR daily_goal <> :dailyGoal)")
    abstract void updateGoal(long userId, String level, int dailyGoal, long now);

    @Query("SELECT level, daily_goal AS dailyGoal, reminder_enabled AS isReminderEnabled, "
            + "reminder_minute AS reminderMinute FROM user_settings WHERE user_id = :userId")
    public abstract Settings find(long userId);

    @Query("SELECT * FROM user_settings WHERE user_id = :userId")
    public abstract SettingsEntity findRow(long userId);

    /**
     * Ghi bản của máy chủ.
     */
    @Query("UPDATE user_settings SET level = :level, daily_goal = :dailyGoal, updated_at = :updatedAt, dirty = 0 "
            + "WHERE user_id = :userId")
    public abstract void applyRemote(long userId, String level, int dailyGoal, long updatedAt);
}
