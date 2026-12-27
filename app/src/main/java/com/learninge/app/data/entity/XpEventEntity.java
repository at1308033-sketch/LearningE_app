package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code xp_events}: lần cộng XP, chỉ thêm; {@code xp_awarded} là số máy chủ đã tính.
 */
@Entity(tableName = "xp_events",
        foreignKeys = {
                @ForeignKey(entity = UserEntity.class, parentColumns = "id", childColumns = "user_id",
                        onDelete = ForeignKey.CASCADE)
        },
        indices = {
                @Index(value = "uuid", unique = true),
                @Index(name = "idx_xp_user_date", value = {"user_id", "local_date"}),
                @Index(name = "idx_xp_events_dirty", value = "dirty")
        })
public class XpEventEntity extends SyncedEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String uuid = "";

    @ColumnInfo(name = "user_id")
    public long userId;

    @NonNull
    @ColumnInfo(name = "source_type")
    public String sourceType = "";

    @ColumnInfo(name = "ref_uuid")
    public String refUuid;

    @ColumnInfo(name = "correct_count")
    public int correctCount;

    @ColumnInfo(name = "wrong_count")
    public int wrongCount;

    @ColumnInfo(name = "total_count")
    public int totalCount;

    @ColumnInfo(name = "xp_local")
    public int xpLocal;

    @ColumnInfo(name = "xp_awarded")
    public Integer xpAwarded;

    @ColumnInfo(name = "occurred_at")
    public long occurredAt;

    @NonNull
    @ColumnInfo(name = "local_date")
    public String localDate = "";
}
