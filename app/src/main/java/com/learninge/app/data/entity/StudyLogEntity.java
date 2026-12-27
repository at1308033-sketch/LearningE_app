package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code study_log}: nhật ký học, chỉ thêm; là nguồn để tính chuỗi ngày.
 */
@Entity(tableName = "study_log",
        foreignKeys = {
                @ForeignKey(entity = UserEntity.class, parentColumns = "id", childColumns = "user_id",
                        onDelete = ForeignKey.CASCADE)
        },
        indices = {
                @Index(value = "uuid", unique = true),
                @Index(name = "idx_log_user_date", value = {"user_id", "study_date"}),
                @Index(name = "idx_study_log_dirty", value = "dirty")
        })
public class StudyLogEntity extends SyncedEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String uuid = "";

    @ColumnInfo(name = "user_id")
    public long userId;

    @NonNull
    @ColumnInfo(name = "activity_type")
    public String activityType = "";

    @ColumnInfo(name = "ref_uuid")
    public String refUuid;

    @NonNull
    @ColumnInfo(name = "study_date")
    public String studyDate = "";

    @ColumnInfo(name = "created_at")
    public long createdAt;
}
