package com.learninge.app.data.repo;

import com.learninge.app.data.dao.CardProgressDao;
import com.learninge.app.data.db.AppDatabase;
import com.learninge.app.data.entity.QuizAnswerEntity;
import com.learninge.app.data.entity.QuizAttemptEntity;
import com.learninge.app.data.model.QuizAnswerInput;
import com.learninge.app.domain.DeckService;
import com.learninge.app.domain.rules.LeitnerScheduler;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Ghi kết quả đánh giá thẻ.
 */
public final class StudyRepository {
    private final AppDatabase database;
    private final CardProgressDao cards;

    public StudyRepository(AppDatabase database) {
        this.database = database;
        cards = database.cardProgressDao();
    }

    /**
     * Trả hộp mới của thẻ.
     */
    public int rate(long userId, long wordId, boolean remembered, LocalDate today, long now) {
        return database.runInTransaction(() -> {
            Integer current = cards.findBox(userId, wordId);
            int box = LeitnerScheduler.nextBox(current, remembered);
            cards.save(userId, wordId, box, LeitnerScheduler.nextReviewDate(box, today), today, now, !remembered);
            return box;
        });
    }

    /**
     * Ghi kết quả bài quiz chủ đề (màn Làm quiz, màn Kết quả quiz) vào bảng quiz_attempts và quiz_answers.
     */
    public long recordQuizAttempt(long userId, long deckId, String attemptUuid, int correctCount, int totalCount,
                                  int durationSec, long now, List<QuizAnswerInput> answers) {
        QuizAttemptEntity attempt = new QuizAttemptEntity();
        attempt.uuid = attemptUuid;
        attempt.userId = userId;
        if (deckId == DeckService.FAVORITES) {
            attempt.sourceType = "FAVORITES";
            attempt.deckId = null;
        } else {
            attempt.sourceType = "DECK";
            attempt.deckId = deckId > 0 ? deckId : null;
        }
        attempt.score = totalCount > 0 ? (int) Math.round(correctCount * 100.0 / totalCount) : 0;
        attempt.correctCount = correctCount;
        attempt.totalCount = totalCount;
        attempt.durationSec = Math.max(1, durationSec);
        attempt.createdAt = now;
        attempt.updatedAt = now;
        return database.runInTransaction(() -> {
            long attemptId = database.quizAttemptDao().insert(attempt);
            if (answers != null) {
                database.quizAttemptDao().insertAnswers(toRows(attemptId, answers));
            }
            return attemptId;
        });
    }

    private static List<QuizAnswerEntity> toRows(long attemptId, List<QuizAnswerInput> answers) {
        List<QuizAnswerEntity> rows = new ArrayList<>();
        for (QuizAnswerInput answer : answers) {
            QuizAnswerEntity row = new QuizAnswerEntity();
            row.attemptId = attemptId;
            row.questionType = answer.questionType() != null ? answer.questionType() : "MC_EN_VI";
            row.wordId = answer.wordId() > 0 ? answer.wordId() : null;
            row.prompt = orEmpty(answer.prompt());
            row.userAnswer = orEmpty(answer.userAnswer());
            row.correctAnswer = orEmpty(answer.correctAnswer());
            row.isCorrect = answer.isCorrect();
            rows.add(row);
        }
        return rows;
    }

    private static String orEmpty(String text) {
        return text == null ? "" : text;
    }
}
