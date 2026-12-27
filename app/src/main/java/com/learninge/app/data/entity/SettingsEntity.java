package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code user_settings}: cài đặt học và chuỗi ngày của người dùng.
 */
@Entity(tableName = "user_settings",
        foreignKeys = {
                @ForeignKey(entity = UserEntity.class, parentColumns = "id", childColumns = "user_id",
                        onDelete = ForeignKey.CASCADE)
        })
public class SettingsEntity {
    @PrimaryKey
    @ColumnInfo(name = "user_id")
    public long userId;

    @NonNull
    @ColumnInfo(defaultValue = "'A1'")
    public String level = "A1";

    @ColumnInfo(name = "daily_goal", defaultValue = "10")
    public int dailyGoal = 10;

    @ColumnInfo(name = "reminder_enabled", defaultValue = "1")
    public boolean reminderEnabled = true;

    @ColumnInfo(name = "reminder_minute", defaultValue = "1200")
    public int reminderMinute = 1200;

    @ColumnInfo(name = "current_streak", defaultValue = "0")
    public int currentStreak;

    @ColumnInfo(name = "longest_streak", defaultValue = "0")
    public int longestStreak;

    @ColumnInfo(name = "last_study_date")
    public String lastStudyDate;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    @ColumnInfo(defaultValue = "0")
    public boolean dirty;
}
