package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code sync_state}: mốc đồng bộ của người dùng trên máy này.
 */
@Entity(tableName = "sync_state",
        foreignKeys = {
                @ForeignKey(entity = UserEntity.class, parentColumns = "id", childColumns = "user_id",
                        onDelete = ForeignKey.CASCADE)
        })
public class SyncStateEntity {
    @PrimaryKey
    @ColumnInfo(name = "user_id")
    public long userId;

    @NonNull
    @ColumnInfo(name = "device_id")
    public String deviceId = "";

    @ColumnInfo(name = "pull_cursor", defaultValue = "0")
    public long pullCursor;

    @ColumnInfo(name = "last_sync_at")
    public Long lastSyncAt;

    @ColumnInfo(name = "last_attempt_at")
    public Long lastAttemptAt;

    @ColumnInfo(name = "last_error_code")
    public String lastErrorCode;

    @ColumnInfo(name = "last_error_at")
    public Long lastErrorAt;

    @ColumnInfo(name = "data_epoch", defaultValue = "1")
    public long dataEpoch = 1;
}
