package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code card_progress}: tiến độ Leitner của một từ.
 */
@Entity(tableName = "card_progress",
        foreignKeys = {
                @ForeignKey(entity = UserEntity.class, parentColumns = "id", childColumns = "user_id",
                        onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = WordEntity.class, parentColumns = "id", childColumns = "word_id",
                        onDelete = ForeignKey.CASCADE)
        },
        indices = {
                @Index(value = {"user_id", "word_id"}, unique = true),
                @Index("word_id"),
                @Index(name = "idx_progress_due", value = {"user_id", "next_review_date"}),
                @Index(name = "idx_progress_dirty", value = "dirty")
        })
public class CardProgressEntity extends SyncedEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "user_id")
    public long userId;

    @ColumnInfo(name = "word_id")
    public long wordId;

    public int box;

    @NonNull
    @ColumnInfo(name = "next_review_date")
    public String nextReviewDate = "";

    @NonNull
    @ColumnInfo(name = "first_learned_date")
    public String firstLearnedDate = "";

    @ColumnInfo(name = "last_reviewed_at")
    public long lastReviewedAt;

    @ColumnInfo(name = "review_count", defaultValue = "0")
    public int reviewCount;

    @ColumnInfo(name = "lapse_count", defaultValue = "0")
    public int lapseCount;
}
