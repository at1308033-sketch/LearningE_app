package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import com.learninge.app.data.entity.LeaderboardCacheEntity;

import java.time.LocalDate;

/**
 * Bảng {@code leaderboard_cache}: bản tải gần nhất để xem khi mất mạng, giữ 2 tuần.
 */
@Dao
public abstract class LeaderboardCacheDao {

    /**
     * Bản đã lưu; {@code payload} là bytes của {@code GetWeeklyResponse}.
     */
    public record Cached(byte[] payload, long fetchedAt) {
    }

    /**
     * Bản mới nhất, hoặc null.
     */
    @Query("SELECT payload, fetched_at AS fetchedAt FROM leaderboard_cache WHERE user_id = :userId "
            + "ORDER BY week_start DESC LIMIT 1")
    public abstract Cached findLatest(long userId);

    @Transaction
    public void save(long userId, LocalDate weekStart, byte[] payload, long now) {
        LeaderboardCacheEntity cache = new LeaderboardCacheEntity();
        cache.userId = userId;
        cache.weekStart = weekStart.toString();
        cache.payload = payload;
        cache.fetchedAt = now;
        replace(cache);
        deleteBefore(userId, weekStart.minusWeeks(1).toString());
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract void replace(LeaderboardCacheEntity cache);

    @Query("DELETE FROM leaderboard_cache WHERE user_id = :userId AND week_start < :weekStart")
    abstract void deleteBefore(long userId, String weekStart);
}
