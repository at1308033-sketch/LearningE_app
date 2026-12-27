package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.learninge.app.data.entity.StudyLogEntity;
import com.learninge.app.data.model.ActivityType;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Bảng {@code study_log}: chỉ thêm, là nguồn để tính chuỗi ngày.
 */
@Dao
public abstract class StudyLogDao {

    public void insert(long userId, ActivityType type, String refUuid, LocalDate day, long now) {
        StudyLogEntity log = new StudyLogEntity();
        log.uuid = UUID.randomUUID().toString();
        log.userId = userId;
        log.activityType = type.name();
        log.refUuid = refUuid;
        log.studyDate = day.toString();
        log.createdAt = now;
        log.updatedAt = now;
        insert(log);
    }

    @Insert
    abstract void insert(StudyLogEntity log);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public abstract long insertIfAbsent(StudyLogEntity log);

    /**
     * Các ngày có học, của mọi máy đã đồng bộ.
     */
    public List<LocalDate> listDays(long userId) {
        List<LocalDate> days = new ArrayList<>();
        for (String day : listStudyDates(userId)) {
            days.add(LocalDate.parse(day));
        }
        return days;
    }

    @Query("SELECT DISTINCT study_date FROM study_log WHERE user_id = :userId")
    abstract List<String> listStudyDates(long userId);

    /**
     * Bộ đang học: phiên gần nhất trong {@code study_log} hoặc thẻ vừa học lần đầu trong {@code card_progress} (kể cả
     * phiên bỏ dở); null nếu chưa có. Chỉ tính thẻ vừa học lần đầu ({@code review_count} 1): ôn thẻ cũ của bộ khác
     * không đổi bộ đang học.
     */
    @Query("SELECT deck_id FROM ("
            + "SELECT d.id AS deck_id, s.created_at AS ts, 1 AS source_rank, s.id AS tie FROM study_log s "
            + "JOIN decks d ON d.uuid = s.ref_uuid AND d.deleted = 0 WHERE s.user_id = :userId "
            + "UNION ALL "
            + "SELECT d.id AS deck_id, p.last_reviewed_at AS ts, 0 AS source_rank, p.id AS tie FROM card_progress p "
            + "JOIN words w ON w.id = p.word_id AND w.deleted = 0 "
            + "JOIN decks d ON d.id = w.deck_id AND d.deleted = 0 WHERE p.user_id = :userId AND p.review_count <= 1"
            + ") ORDER BY ts DESC, source_rank DESC, tie DESC LIMIT 1")
    public abstract Long findLastDeckId(long userId);
}
