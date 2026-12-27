package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.learninge.app.data.entity.FavoriteEntity;

/**
 * Bảng {@code favorites}: bỏ thích là đánh dấu xóa để máy khác cũng biết.
 */
@Dao
public abstract class FavoriteDao {

    @Query("SELECT EXISTS (SELECT 1 FROM favorites WHERE user_id = :userId AND word_id = :wordId AND deleted = 0)")
    public abstract boolean isFavorite(long userId, long wordId);

    @Query("SELECT * FROM favorites WHERE user_id = :userId AND word_id = :wordId")
    public abstract FavoriteEntity find(long userId, long wordId);

    @Insert
    public abstract void insert(FavoriteEntity favorite);

    @Update
    public abstract void update(FavoriteEntity favorite);

    /**
     * UPDATE, 0 dòng thì INSERT; nơi gọi mở giao dịch.
     */
    public void set(long userId, long wordId, boolean isFavorite, long now) {
        if (setDeleted(userId, wordId, !isFavorite, now) > 0) {
            return;
        }
        FavoriteEntity favorite = new FavoriteEntity();
        favorite.userId = userId;
        favorite.wordId = wordId;
        favorite.createdAt = now;
        favorite.deleted = !isFavorite;
        favorite.updatedAt = now;
        insert(favorite);
    }

    @Query("UPDATE favorites SET deleted = :isDeleted, dirty = 1, updated_at = :now "
            + "WHERE user_id = :userId AND word_id = :wordId")
    abstract int setDeleted(long userId, long wordId, boolean isDeleted, long now);
}
