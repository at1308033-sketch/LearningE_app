package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;

/**
 * Bảng {@code leaderboard_cache}: bảng xếp hạng tải gần nhất để xem khi mất mạng.
 */
@Entity(tableName = "leaderboard_cache",
        primaryKeys = {"user_id", "week_start"},
        foreignKeys = {
                @ForeignKey(entity = UserEntity.class, parentColumns = "id", childColumns = "user_id",
                        onDelete = ForeignKey.CASCADE)
        })
public class LeaderboardCacheEntity {
    @ColumnInfo(name = "user_id")
    public long userId;

    @NonNull
    @ColumnInfo(name = "week_start")
    public String weekStart = "";

    @NonNull
    public byte[] payload = new byte[0];

    @ColumnInfo(name = "fetched_at")
    public long fetchedAt;
}
