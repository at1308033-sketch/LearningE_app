package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Query;

import com.learninge.app.domain.rules.ChestCounts;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Truy vấn tổng hợp cho màn Tiến độ.
 */
@Dao
public abstract class StatisticsDao {

    record BoxCount(int box, int total) {
    }

    record DayCount(String day, int total) {
    }

    /**
     * Tổng số từ người dùng học được: bộ có sẵn và bộ của chính họ.
     */
    @Query("SELECT COUNT(*) FROM words w JOIN decks d ON d.id = w.deck_id WHERE w.deleted = 0 AND d.deleted = 0 "
            + "AND (d.owner_user_id IS NULL OR d.owner_user_id = :userId)")
    public abstract int countWords(long userId);

    /**
     * Số thẻ ở hộp 1..5.
     */
    public List<Integer> countByBox(long userId) {
        Map<Integer, Integer> byBox = new HashMap<>();
        for (BoxCount count : listBoxCounts(userId)) {
            byBox.put(count.box(), count.total());
        }
        return ChestCounts.fromBoxMap(byBox);
    }

    @Query("SELECT p.box, COUNT(*) AS total FROM card_progress p "
            + "JOIN words w ON w.id = p.word_id AND w.deleted = 0 WHERE p.user_id = :userId GROUP BY p.box")
    abstract List<BoxCount> listBoxCounts(long userId);

    /**
     * Số hoạt động học theo ngày, từ {@code fromDay} trở đi.
     */
    public Map<String, Integer> countActivities(long userId, String fromDay) {
        Map<String, Integer> result = new HashMap<>();
        for (DayCount count : listDayCounts(userId, fromDay)) {
            result.put(count.day(), count.total());
        }
        return result;
    }

    @Query("SELECT study_date AS day, COUNT(*) AS total FROM study_log "
            + "WHERE user_id = :userId AND study_date >= :fromDay GROUP BY study_date")
    abstract List<DayCount> listDayCounts(long userId, String fromDay);

    /**
     * Điểm quiz trung bình từ thời điểm đã cho; null nếu không có lượt nào.
     */
    @Query("SELECT CAST(ROUND(AVG(score)) AS INTEGER) FROM quiz_attempts "
            + "WHERE user_id = :userId AND created_at >= :sinceMillis")
    public abstract Integer averageQuizScore(long userId, long sinceMillis);
}
