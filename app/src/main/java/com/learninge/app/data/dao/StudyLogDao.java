package com.learninge.app.data.dao;

import android.content.ContentValues;
import android.database.Cursor;

import com.learninge.app.data.db.DatabaseHelper;
import com.learninge.app.data.db.DbContract.StudyLog;
import com.learninge.app.data.db.DbContract.Sync;
import com.learninge.app.data.model.ActivityType;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Bảng {@code study_log}: chỉ thêm, là nguồn để tính chuỗi ngày.
 */
public final class StudyLogDao {
    private final DatabaseHelper database;

    public StudyLogDao(DatabaseHelper database) {
        this.database = database;
    }

    public void insert(long userId, ActivityType type, String refUuid, LocalDate day, long now) {
        ContentValues values = new ContentValues();
        values.put(Sync.UUID, UUID.randomUUID().toString());
        values.put(StudyLog.USER_ID, userId);
        values.put(StudyLog.ACTIVITY_TYPE, type.name());
        values.put(StudyLog.REF_UUID, refUuid);
        values.put(StudyLog.STUDY_DATE, day.toString());
        values.put(StudyLog.CREATED_AT, now);
        values.put(Sync.UPDATED_AT, now);
        database.getWritableDatabase().insertOrThrow(StudyLog.TABLE, null, values);
    }

    /**
     * Các ngày có học, của mọi máy đã đồng bộ.
     */
    public List<LocalDate> listDays(long userId) {
        List<LocalDate> days = new ArrayList<>();
        try (Cursor cursor = database.getReadableDatabase().rawQuery(
                "SELECT DISTINCT study_date FROM study_log WHERE user_id = ?", new String[]{String.valueOf(userId)})) {
            while (cursor.moveToNext()) {
                days.add(LocalDate.parse(cursor.getString(0)));
            }
        }
        return days;
    }

    /**
     * Bộ đang học: phiên gần nhất trong {@code study_log} hoặc thẻ vừa học lần đầu trong {@code card_progress} (kể cả
     * phiên bỏ dở); null nếu chưa có.
     */
    public Long findLastDeckId(long userId) {
        String uid = String.valueOf(userId);
        String sql = "SELECT deck_id FROM ("
                + "SELECT d.id AS deck_id, s.created_at AS ts, 1 AS source_rank, s.id AS tie "
                + "FROM study_log s "
                + "JOIN decks d ON d.uuid = s.ref_uuid AND d.deleted = 0 "
                + "WHERE s.user_id = ? "
                + "UNION ALL "
                + "SELECT d.id AS deck_id, p.last_reviewed_at AS ts, 0 AS source_rank, p.id AS tie "
                + "FROM card_progress p "
                + "JOIN words w ON w.id = p.word_id AND w.deleted = 0 "
                + "JOIN decks d ON d.id = w.deck_id AND d.deleted = 0 "
                // Chỉ thẻ vừa học lần đầu (review_count 1): ôn thẻ cũ của bộ khác không đổi bộ đang học.
                + "WHERE p.user_id = ? AND p.review_count <= 1"
                + ") ORDER BY ts DESC, source_rank DESC, tie DESC LIMIT 1";
        try (Cursor cursor = database.getReadableDatabase().rawQuery(sql, new String[]{uid, uid})) {
            return cursor.moveToFirst() ? Long.valueOf(cursor.getLong(0)) : null;
        }
    }
}
