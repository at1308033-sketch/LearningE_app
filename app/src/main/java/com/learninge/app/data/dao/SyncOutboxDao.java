package com.learninge.app.data.dao;

import android.database.Cursor;

import androidx.room.Dao;
import androidx.room.Query;

/**
 * Bản ghi chờ đẩy của từng bảng đồng bộ. Ba cột đầu luôn là {@code k} (khóa), {@code u} (thời điểm sửa) và {@code d}
 * (đã xóa); các cột sau giữ đúng tên trường gửi lên máy chủ nên trả {@link Cursor}.
 */
@Dao
public interface SyncOutboxDao {

    @Query("SELECT '' AS k, updated_at AS u, 0 AS d, level, daily_goal FROM user_settings "
            + "WHERE user_id = :userId AND dirty = 1 ORDER BY u LIMIT :limit")
    Cursor settings(long userId, int limit);

    @Query("SELECT uuid AS k, updated_at AS u, deleted AS d, name, description, language_code, icon, is_default, "
            + "sort_order, created_at FROM decks WHERE owner_user_id = :userId AND dirty = 1 ORDER BY u LIMIT :limit")
    Cursor decks(long userId, int limit);

    @Query("SELECT w.uuid AS k, w.updated_at AS u, w.deleted AS d, d.uuid AS deck_uuid, w.term, w.reading, "
            + "w.part_of_speech, w.meaning_vi, w.example, w.example_translation, w.sort_order, w.created_at "
            + "FROM words w JOIN decks d ON d.id = w.deck_id WHERE d.owner_user_id = :userId AND w.dirty = 1 "
            + "ORDER BY u LIMIT :limit")
    Cursor words(long userId, int limit);

    @Query("SELECT w.uuid AS k, p.updated_at AS u, 0 AS d, p.box, p.next_review_date, p.first_learned_date, "
            + "p.last_reviewed_at, p.review_count, p.lapse_count FROM card_progress p "
            + "JOIN words w ON w.id = p.word_id WHERE p.user_id = :userId AND p.dirty = 1 ORDER BY u LIMIT :limit")
    Cursor cards(long userId, int limit);

    @Query("SELECT w.uuid AS k, f.updated_at AS u, f.deleted AS d, f.created_at FROM favorites f "
            + "JOIN words w ON w.id = f.word_id WHERE f.user_id = :userId AND f.dirty = 1 ORDER BY u LIMIT :limit")
    Cursor favorites(long userId, int limit);

    @Query("SELECT uuid AS k, updated_at AS u, 0 AS d, activity_type, ref_uuid, study_date, created_at "
            + "FROM study_log WHERE user_id = :userId AND dirty = 1 ORDER BY u LIMIT :limit")
    Cursor studyLog(long userId, int limit);

    @Query("SELECT q.uuid AS k, q.updated_at AS u, 0 AS d, q.source_type, d.uuid AS deck_ref, q.score, "
            + "q.correct_count, q.total_count, q.duration_sec, q.created_at FROM quiz_attempts q "
            + "LEFT JOIN decks d ON d.id = q.deck_id WHERE q.user_id = :userId AND q.dirty = 1 "
            + "ORDER BY u LIMIT :limit")
    Cursor quizAttempts(long userId, int limit);

    @Query("SELECT a.uuid AS k, a.updated_at AS u, 0 AS d, t.code AS test_code, a.score, a.correct_count, "
            + "a.total_count, a.duration_sec, a.started_at, a.submitted_at FROM exam_attempts a "
            + "JOIN exam_tests t ON t.id = a.test_id WHERE a.user_id = :userId AND a.dirty = 1 "
            + "ORDER BY u LIMIT :limit")
    Cursor examAttempts(long userId, int limit);

    @Query("SELECT uuid AS k, updated_at AS u, 0 AS d, source_type, ref_uuid, correct_count, wrong_count, "
            + "total_count, occurred_at FROM xp_events WHERE user_id = :userId AND dirty = 1 ORDER BY u LIMIT :limit")
    Cursor xpEvents(long userId, int limit);

    // Xóa cờ chỉ khi bản ghi không bị sửa tiếp trong lúc đẩy (so updated_at). serverSeq null = giữ số cũ.

    @Query("UPDATE user_settings SET dirty = 0 WHERE user_id = :userId AND updated_at = :updatedAt")
    void confirmSettings(long userId, long updatedAt);

    @Query("UPDATE card_progress SET dirty = 0, server_seq = COALESCE(:serverSeq, server_seq) "
            + "WHERE user_id = :userId AND word_id = (SELECT id FROM words WHERE uuid = :wordUuid) "
            + "AND updated_at = :updatedAt")
    void confirmCard(long userId, String wordUuid, long updatedAt, Long serverSeq);

    @Query("UPDATE favorites SET dirty = 0, server_seq = COALESCE(:serverSeq, server_seq) "
            + "WHERE user_id = :userId AND word_id = (SELECT id FROM words WHERE uuid = :wordUuid) "
            + "AND updated_at = :updatedAt")
    void confirmFavorite(long userId, String wordUuid, long updatedAt, Long serverSeq);

    @Query("UPDATE decks SET dirty = 0, server_seq = COALESCE(:serverSeq, server_seq) "
            + "WHERE uuid = :uuid AND updated_at = :updatedAt")
    void confirmDeck(String uuid, long updatedAt, Long serverSeq);

    @Query("UPDATE words SET dirty = 0, server_seq = COALESCE(:serverSeq, server_seq) "
            + "WHERE uuid = :uuid AND updated_at = :updatedAt")
    void confirmWord(String uuid, long updatedAt, Long serverSeq);

    @Query("UPDATE study_log SET dirty = 0, server_seq = COALESCE(:serverSeq, server_seq) "
            + "WHERE uuid = :uuid AND updated_at = :updatedAt")
    void confirmStudyLog(String uuid, long updatedAt, Long serverSeq);

    @Query("UPDATE quiz_attempts SET dirty = 0, server_seq = COALESCE(:serverSeq, server_seq) "
            + "WHERE uuid = :uuid AND updated_at = :updatedAt")
    void confirmQuizAttempt(String uuid, long updatedAt, Long serverSeq);

    @Query("UPDATE exam_attempts SET dirty = 0, server_seq = COALESCE(:serverSeq, server_seq) "
            + "WHERE uuid = :uuid AND updated_at = :updatedAt")
    void confirmExamAttempt(String uuid, long updatedAt, Long serverSeq);

    @Query("UPDATE xp_events SET dirty = 0, server_seq = COALESCE(:serverSeq, server_seq) "
            + "WHERE uuid = :uuid AND updated_at = :updatedAt")
    void confirmXpEvent(String uuid, long updatedAt, Long serverSeq);

    // Bản ghi chỉ-thêm mà máy đã có: khỏi đẩy vì máy chủ cũng đã có.

    @Query("UPDATE study_log SET dirty = 0, server_seq = :serverSeq WHERE uuid = :uuid")
    void markKnownStudyLog(String uuid, long serverSeq);

    @Query("UPDATE quiz_attempts SET dirty = 0, server_seq = :serverSeq WHERE uuid = :uuid")
    void markKnownQuizAttempt(String uuid, long serverSeq);

    @Query("UPDATE exam_attempts SET dirty = 0, server_seq = :serverSeq WHERE uuid = :uuid")
    void markKnownExamAttempt(String uuid, long serverSeq);

    @Query("UPDATE xp_events SET dirty = 0, server_seq = :serverSeq WHERE uuid = :uuid")
    void markKnownXpEvent(String uuid, long serverSeq);

    /**
     * Sau lần kéo đầu tiên mà server vẫn chưa có bộ mặc định thì đẩy bản trên máy lên, cùng mã tất định.
     */
    @Query("UPDATE decks SET dirty = 1 WHERE owner_user_id = :userId AND is_default = 1 AND server_seq IS NULL")
    void queueMissingNotebook(long userId);

    /**
     * {@code updated_at = 0}: cài đặt mặc định chưa ai sửa, máy chủ không nhận.
     */
    @Query("UPDATE user_settings SET dirty = 1 WHERE user_id = :userId AND updated_at > 0")
    void queueSettings(long userId);

    @Query("UPDATE decks SET dirty = 1 WHERE owner_user_id = :userId")
    void queueDecks(long userId);

    @Query("UPDATE words SET dirty = 1 WHERE deck_id IN (SELECT id FROM decks WHERE owner_user_id = :userId)")
    void queueWords(long userId);

    @Query("UPDATE card_progress SET dirty = 1 WHERE user_id = :userId")
    void queueCards(long userId);

    @Query("UPDATE favorites SET dirty = 1 WHERE user_id = :userId")
    void queueFavorites(long userId);

    @Query("UPDATE study_log SET dirty = 1 WHERE user_id = :userId")
    void queueStudyLog(long userId);

    @Query("UPDATE quiz_attempts SET dirty = 1 WHERE user_id = :userId")
    void queueQuizAttempts(long userId);

    @Query("UPDATE exam_attempts SET dirty = 1 WHERE user_id = :userId AND status = 'SUBMITTED'")
    void queueExamAttempts(long userId);

    @Query("UPDATE xp_events SET dirty = 1 WHERE user_id = :userId")
    void queueXpEvents(long userId);
}
