package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code quiz_attempts}: một lượt quiz đã làm.
 */
@Entity(tableName = "quiz_attempts",
        foreignKeys = {
                @ForeignKey(entity = UserEntity.class, parentColumns = "id", childColumns = "user_id",
                        onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = DeckEntity.class, parentColumns = "id", childColumns = "deck_id",
                        onDelete = ForeignKey.SET_NULL)
        },
        indices = {
                @Index(value = "uuid", unique = true),
                @Index("deck_id"),
                @Index(name = "idx_attempts_user_time", value = {"user_id", "created_at"}),
                @Index(name = "idx_quiz_attempts_dirty", value = "dirty")
        })
public class QuizAttemptEntity extends SyncedEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String uuid = "";

    @ColumnInfo(name = "user_id")
    public long userId;

    @NonNull
    @ColumnInfo(name = "source_type")
    public String sourceType = "";

    @ColumnInfo(name = "deck_id")
    public Long deckId;

    public int score;

    @ColumnInfo(name = "correct_count")
    public int correctCount;

    @ColumnInfo(name = "total_count")
    public int totalCount;

    @ColumnInfo(name = "duration_sec")
    public int durationSec;

    @ColumnInfo(name = "created_at")
    public long createdAt;
}
