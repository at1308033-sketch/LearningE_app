package com.learninge.app.data.repo;

import android.database.Cursor;

import com.learninge.app.data.dao.SyncOutboxDao;
import com.learninge.app.data.db.AppDatabase;
import com.learninge.app.data.model.SyncRecord;
import com.learninge.app.data.model.SyncType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bản ghi chờ đẩy ({@code dirty = 1}) và việc xóa cờ sau khi server xác nhận.
 */
public final class SyncOutbox {
    private static final int META_COLUMNS = 3;

    private final SyncOutboxDao dao;

    public SyncOutbox(AppDatabase database) {
        dao = database.syncOutboxDao();
    }

    /**
     * Lô kế tiếp: cha trước con, trong mỗi loại theo thời điểm sửa.
     */
    public List<SyncRecord> next(long userId, int limit) {
        List<SyncRecord> batch = new ArrayList<>();
        for (SyncType type : SyncType.values()) {
            int room = limit - batch.size();
            if (room > 0) {
                batch.addAll(read(type, userId, room));
            }
        }
        return batch;
    }

    /**
     * Xóa cờ chỉ khi bản ghi không bị sửa tiếp trong lúc đẩy (so {@code updated_at}).
     */
    public void confirm(long userId, SyncRecord sent, long serverSeq) {
        long updatedAt = sent.updatedAt();
        Long seq = serverSeq > 0 ? serverSeq : null;
        switch (sent.type()) {
            case SETTINGS -> dao.confirmSettings(userId, updatedAt);
            case DECK -> dao.confirmDeck(sent.key(), updatedAt, seq);
            case WORD -> dao.confirmWord(sent.key(), updatedAt, seq);
            case CARD_PROGRESS -> dao.confirmCard(userId, sent.key(), updatedAt, seq);
            case FAVORITE -> dao.confirmFavorite(userId, sent.key(), updatedAt, seq);
            case STUDY_LOG -> dao.confirmStudyLog(sent.key(), updatedAt, seq);
            case QUIZ_ATTEMPT -> dao.confirmQuizAttempt(sent.key(), updatedAt, seq);
            case EXAM_ATTEMPT -> dao.confirmExamAttempt(sent.key(), updatedAt, seq);
            case XP_EVENT -> dao.confirmXpEvent(sent.key(), updatedAt, seq);
        }
    }

    /**
     * Sau lần kéo đầu tiên mà server vẫn chưa có bộ mặc định thì đẩy bản trên máy lên, cùng mã tất định.
     */
    public void queueMissingNotebook(long userId) {
        dao.queueMissingNotebook(userId);
    }

    /**
     * Đánh dấu chờ đẩy mọi bản ghi của người dùng, kể cả bản đã xóa.
     */
    public void queueAll(long userId) {
        dao.queueSettings(userId);
        dao.queueDecks(userId);
        dao.queueWords(userId);
        dao.queueCards(userId);
        dao.queueFavorites(userId);
        dao.queueStudyLog(userId);
        dao.queueQuizAttempts(userId);
        dao.queueExamAttempts(userId);
        dao.queueXpEvents(userId);
    }

    private Cursor open(SyncType type, long userId, int limit) {
        return switch (type) {
            case SETTINGS -> dao.settings(userId, limit);
            case DECK -> dao.decks(userId, limit);
            case WORD -> dao.words(userId, limit);
            case CARD_PROGRESS -> dao.cards(userId, limit);
            case FAVORITE -> dao.favorites(userId, limit);
            case STUDY_LOG -> dao.studyLog(userId, limit);
            case QUIZ_ATTEMPT -> dao.quizAttempts(userId, limit);
            case EXAM_ATTEMPT -> dao.examAttempts(userId, limit);
            case XP_EVENT -> dao.xpEvents(userId, limit);
        };
    }

    private List<SyncRecord> read(SyncType type, long userId, int limit) {
        List<SyncRecord> records = new ArrayList<>();
        try (Cursor cursor = open(type, userId, limit)) {
            while (cursor.moveToNext()) {
                Map<String, Object> fields = new HashMap<>();
                for (int i = META_COLUMNS; i < cursor.getColumnCount(); i++) {
                    fields.put(cursor.getColumnName(i), value(cursor, i));
                }
                records.add(new SyncRecord(type, cursor.getString(0), cursor.getLong(1), cursor.getInt(2) == 1, 0,
                        fields));
            }
        }
        return records;
    }

    private static Object value(Cursor cursor, int column) {
        return switch (cursor.getType(column)) {
            case Cursor.FIELD_TYPE_NULL -> null;
            case Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(column);
            default -> cursor.getString(column);
        };
    }
}
