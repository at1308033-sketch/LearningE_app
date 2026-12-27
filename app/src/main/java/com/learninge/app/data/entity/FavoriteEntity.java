package com.learninge.app.data.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;

/**
 * Bảng {@code favorites}: từ yêu thích; bỏ thích là đánh dấu xóa.
 */
@Entity(tableName = "favorites",
        primaryKeys = {"user_id", "word_id"},
        foreignKeys = {
                @ForeignKey(entity = UserEntity.class, parentColumns = "id", childColumns = "user_id",
                        onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = WordEntity.class, parentColumns = "id", childColumns = "word_id",
                        onDelete = ForeignKey.CASCADE)
        },
        indices = {
                @Index("word_id"),
                @Index(name = "idx_favorites_dirty", value = "dirty")
        })
public class FavoriteEntity extends SyncedEntity {
    @ColumnInfo(name = "user_id")
    public long userId;

    @ColumnInfo(name = "word_id")
    public long wordId;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(defaultValue = "0")
    public boolean deleted;
}
