package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.learninge.app.data.entity.QuizAnswerEntity;
import com.learninge.app.data.entity.QuizAttemptEntity;
import com.learninge.app.data.model.QuizAttemptSummary;
import com.learninge.app.data.model.QuizWrongAnswer;
import com.learninge.app.domain.DeckService;

import java.util.List;

/**
 * Lượt quiz và câu trả lời ({@code quiz_attempts}, {@code quiz_answers}).
 */
@Dao
public interface QuizAttemptDao {
    String SELECT_SUMMARY = "SELECT a.id, "
            + "CASE WHEN a.source_type = 'FAVORITES' THEN " + DeckService.FAVORITES
            + " ELSE COALESCE(a.deck_id, -1) END AS deckId, "
            + "CASE WHEN a.source_type = 'FAVORITES' THEN '" + DeckService.FAVORITES_NAME + "' "
            + "WHEN a.deck_id = " + DeckService.FAVORITES + " THEN '" + DeckService.FAVORITES_NAME + "' "
            + "WHEN TRIM(COALESCE(d.name, '')) = '' THEN 'Quiz' ELSE d.name END AS deckName, "
            + "a.source_type AS sourceType, a.score, a.correct_count AS correctCount, a.total_count AS totalCount, "
            + "a.duration_sec AS durationSec, a.created_at AS createdAt FROM quiz_attempts a "
            + "LEFT JOIN decks d ON d.id = a.deck_id ";

    @Query(SELECT_SUMMARY + "WHERE a.user_id = :userId ORDER BY a.created_at DESC, a.id DESC")
    List<QuizAttemptSummary> listByUser(long userId);

    @Query(SELECT_SUMMARY + "WHERE a.id = :attemptId AND a.user_id = :userId")
    QuizAttemptSummary findById(long attemptId, long userId);

    @Query("SELECT COALESCE(word_id, -1) AS wordId, prompt, user_answer AS userAnswer, "
            + "correct_answer AS correctAnswer FROM quiz_answers WHERE attempt_id = :attemptId AND is_correct = 0 "
            + "ORDER BY id")
    List<QuizWrongAnswer> listWrongAnswers(long attemptId);

    @Insert
    long insert(QuizAttemptEntity attempt);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertIfAbsent(QuizAttemptEntity attempt);

    @Insert
    void insertAnswers(List<QuizAnswerEntity> answers);
}
