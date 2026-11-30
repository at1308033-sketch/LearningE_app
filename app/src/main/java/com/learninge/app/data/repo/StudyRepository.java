package com.learninge.app.data.repo;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

import com.learninge.app.data.dao.CardProgressDao;
import com.learninge.app.data.db.DatabaseHelper;
import com.learninge.app.data.db.DbContract;
import com.learninge.app.domain.rules.LeitnerScheduler;

import java.time.LocalDate;

/**
 * Ghi kết quả đánh giá thẻ (BR-011, BR-012, BR-015).
 */
public final class StudyRepository {
    private final DatabaseHelper database;
    private final CardProgressDao cards;

    public StudyRepository(DatabaseHelper database) {
        this.database = database;
        cards = new CardProgressDao(database);
    }

    /**
     * Trả hộp mới của thẻ.
     */
    public int rate(long userId, long wordId, boolean remembered, LocalDate today, long now) {
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            Integer current = cards.findBox(userId, wordId);
            int box = LeitnerScheduler.nextBox(current, remembered);
            cards.save(userId, wordId, box, LeitnerScheduler.nextReviewDate(box, today), today, now);
            db.setTransactionSuccessful();
            return box;
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Ghi kết quả bài quiz chủ đề (SCR-13, SCR-14) vào bảng quiz_attempts.
     */
    public void recordQuizAttempt(long userId, long deckId, String attemptUuid, int correctCount, int totalCount,
                                  int durationSec, long now) {
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            int score = totalCount > 0 ? (correctCount * 100 / totalCount) : 0;
            ContentValues values = new ContentValues();
            values.put(DbContract.Sync.UUID, attemptUuid);
            values.put(DbContract.QuizAttempts.USER_ID, userId);
            values.put(DbContract.QuizAttempts.SOURCE_TYPE, "DECK");
            if (deckId > 0) {
                values.put(DbContract.QuizAttempts.DECK_ID, deckId);
            }
            values.put(DbContract.QuizAttempts.SCORE, score);
            values.put(DbContract.QuizAttempts.CORRECT_COUNT, correctCount);
            values.put(DbContract.QuizAttempts.TOTAL_COUNT, totalCount);
            values.put(DbContract.QuizAttempts.DURATION_SEC, Math.max(1, durationSec));
            values.put(DbContract.QuizAttempts.CREATED_AT, now);
            values.put(DbContract.Sync.UPDATED_AT, now);
            values.put(DbContract.Sync.DIRTY, 1);
            db.insert(DbContract.QuizAttempts.TABLE, null, values);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}
