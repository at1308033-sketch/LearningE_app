package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code exam_attempts}: lượt thi; chỉ lượt đã nộp mới được chờ đẩy.
 */
@Entity(tableName = "exam_attempts",
        foreignKeys = {
                @ForeignKey(entity = UserEntity.class, parentColumns = "id", childColumns = "user_id",
                        onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = ExamTestEntity.class, parentColumns = "id", childColumns = "test_id",
                        onDelete = ForeignKey.CASCADE)
        },
        indices = {
                @Index(value = "uuid", unique = true),
                @Index("test_id"),
                @Index(name = "idx_exam_attempts_user", value = {"user_id", "test_id", "status"}),
                @Index(name = "idx_exam_attempts_dirty", value = "dirty")
        })
public class ExamAttemptEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String uuid = "";

    @ColumnInfo(name = "user_id")
    public long userId;

    @ColumnInfo(name = "test_id")
    public long testId;

    @NonNull
    public String status = "";

    @ColumnInfo(name = "started_at")
    public long startedAt;

    @ColumnInfo(name = "submitted_at")
    public Long submittedAt;

    public Integer score;

    @ColumnInfo(name = "correct_count")
    public Integer correctCount;

    @ColumnInfo(name = "total_count")
    public int totalCount;

    @ColumnInfo(name = "duration_sec")
    public Integer durationSec;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    @ColumnInfo(defaultValue = "0")
    public boolean dirty;

    @ColumnInfo(name = "server_seq")
    public Long serverSeq;
}
