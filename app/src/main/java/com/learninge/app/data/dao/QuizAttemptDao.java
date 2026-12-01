package com.learninge.app.data.dao;

import android.database.Cursor;

import com.learninge.app.data.db.DatabaseHelper;
import com.learninge.app.data.model.QuizAttemptSummary;
import com.learninge.app.data.model.QuizWrongAnswer;
import com.learninge.app.domain.DeckService;

import java.util.ArrayList;
import java.util.List;

/**
 * Truy vấn lịch sử lượt quiz và câu trả lời sai ({@code quiz_attempts}, {@code quiz_answers}).
 */
public final class QuizAttemptDao {
    private static final String SELECT_SUMMARY =
            "SELECT a.id, a.deck_id, d.name, a.source_type, a.score, a.correct_count, a.total_count, "
                    + "a.duration_sec, a.created_at FROM quiz_attempts a "
                    + "LEFT JOIN decks d ON d.id = a.deck_id ";

    private final DatabaseHelper database;

    public QuizAttemptDao(DatabaseHelper database) {
        this.database = database;
    }

    public List<QuizAttemptSummary> listByUser(long userId) {
        List<QuizAttemptSummary> result = new ArrayList<>();
        try (Cursor cursor = database.getReadableDatabase().rawQuery(
                SELECT_SUMMARY + "WHERE a.user_id = ? ORDER BY a.created_at DESC, a.id DESC",
                new String[]{String.valueOf(userId)})) {
            while (cursor.moveToNext()) {
                result.add(readSummary(cursor));
            }
        }
        return result;
    }

    public QuizAttemptSummary findById(long attemptId, long userId) {
        try (Cursor cursor = database.getReadableDatabase().rawQuery(
                SELECT_SUMMARY + "WHERE a.id = ? AND a.user_id = ?",
                new String[]{String.valueOf(attemptId), String.valueOf(userId)})) {
            return cursor.moveToFirst() ? readSummary(cursor) : null;
        }
    }

    public List<QuizWrongAnswer> listWrongAnswers(long attemptId) {
        List<QuizWrongAnswer> result = new ArrayList<>();
        try (Cursor cursor = database.getReadableDatabase().rawQuery(
                "SELECT word_id, prompt, user_answer, correct_answer FROM quiz_answers "
                        + "WHERE attempt_id = ? AND is_correct = 0 ORDER BY id ASC",
                new String[]{String.valueOf(attemptId)})) {
            while (cursor.moveToNext()) {
                long wordId = cursor.isNull(0) ? -1L : cursor.getLong(0);
                result.add(new QuizWrongAnswer(wordId, cursor.getString(1),
                        cursor.getString(2), cursor.getString(3)));
            }
        }
        return result;
    }

    private static QuizAttemptSummary readSummary(Cursor cursor) {
        long deckId = cursor.isNull(1) ? -1L : cursor.getLong(1);
        String rawName = cursor.isNull(2) ? null : cursor.getString(2);
        String deckName;
        if (deckId == DeckService.FAVORITES) {
            deckName = DeckService.FAVORITES_NAME;
        } else if (rawName == null || rawName.isBlank()) {
            deckName = "Quiz";
        } else {
            deckName = rawName;
        }
        return new QuizAttemptSummary(
                cursor.getLong(0),
                deckId,
                deckName,
                cursor.getString(3),
                cursor.getInt(4),
                cursor.getInt(5),
                cursor.getInt(6),
                cursor.getInt(7),
                cursor.getLong(8));
    }
}
