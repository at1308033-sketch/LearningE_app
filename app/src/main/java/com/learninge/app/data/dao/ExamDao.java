package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.TypeConverters;
import androidx.room.Update;

import com.learninge.app.data.entity.ExamAnswerEntity;
import com.learninge.app.data.entity.ExamAttemptEntity;
import com.learninge.app.data.entity.ExamQuestionEntity;
import com.learninge.app.data.entity.ExamTestEntity;
import com.learninge.app.data.io.OptionsJson;
import com.learninge.app.data.model.ExamAttempt;
import com.learninge.app.data.model.ExamQuestion;
import com.learninge.app.data.model.ExamTest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Các bảng {@code exam_*}.
 */
@Dao
public abstract class ExamDao {
    public static final String IN_PROGRESS = "IN_PROGRESS";
    public static final String SUBMITTED = "SUBMITTED";

    private static final String HAS_IN_PROGRESS = "EXISTS (SELECT 1 FROM exam_attempts a WHERE a.test_id = t.id "
            + "AND a.user_id = :userId AND a.status = 'IN_PROGRESS')";
    private static final String TEST = "SELECT t.id, t.code, t.exam_tag AS examTag, t.title, "
            + "t.part_label AS partLabel, t.question_count AS questionCount, t.duration_sec AS durationSec, "
            + "(SELECT MAX(a.score) FROM exam_attempts a WHERE a.test_id = t.id AND a.user_id = :userId "
            + "AND a.status = 'SUBMITTED') AS bestScore, " + HAS_IN_PROGRESS + " AS isInProgress FROM exam_tests t ";

    /**
     * Đề đã ngừng dùng chỉ hiện khi còn lượt làm dở.
     */
    @Query(TEST + "WHERE t.retired = 0 OR " + HAS_IN_PROGRESS + " ORDER BY t.sort_order, t.id")
    public abstract List<ExamTest> listTests(long userId);

    @Query(TEST + "WHERE t.code = :code")
    public abstract ExamTest findTest(long userId, String code);

    @Query(TEST + "WHERE t.id = :testId")
    abstract ExamTest findTestById(long userId, long testId);

    public ExamAttempt findInProgress(long userId, long testId) {
        return toAttempt(findInProgressRow(userId, testId));
    }

    public ExamAttempt findAttempt(long userId, long attemptId) {
        return toAttempt(findAttemptRow(userId, attemptId));
    }

    /**
     * Các lượt đã nộp, mới nhất trước.
     */
    public List<ExamAttempt> listSubmitted(long userId) {
        List<ExamAttempt> result = new ArrayList<>();
        for (ExamAttemptEntity row : listSubmittedRows(userId)) {
            result.add(toAttempt(row));
        }
        return result;
    }

    @Query("SELECT * FROM exam_attempts WHERE user_id = :userId AND test_id = :testId AND status = 'IN_PROGRESS' "
            + "ORDER BY id DESC LIMIT 1")
    abstract ExamAttemptEntity findInProgressRow(long userId, long testId);

    @Query("SELECT * FROM exam_attempts WHERE user_id = :userId AND id = :attemptId")
    abstract ExamAttemptEntity findAttemptRow(long userId, long attemptId);

    @Query("SELECT * FROM exam_attempts WHERE user_id = :userId AND status = 'SUBMITTED' "
            + "ORDER BY submitted_at DESC, id DESC")
    abstract List<ExamAttemptEntity> listSubmittedRows(long userId);

    public long insertAttempt(long userId, ExamTest test, long now) {
        ExamAttemptEntity attempt = new ExamAttemptEntity();
        attempt.uuid = UUID.randomUUID().toString();
        attempt.userId = userId;
        attempt.testId = test.id();
        attempt.status = IN_PROGRESS;
        attempt.startedAt = now;
        attempt.totalCount = test.questionCount();
        attempt.updatedAt = now;
        return insert(attempt);
    }

    @Insert
    abstract long insert(ExamAttemptEntity attempt);

    /**
     * Lượt đã nộp mới được chờ đẩy.
     */
    @Query("UPDATE exam_attempts SET status = 'SUBMITTED', submitted_at = :now, score = :score, "
            + "correct_count = :correct, total_count = :total, duration_sec = :durationSec, dirty = 1, "
            + "updated_at = :now WHERE id = :attemptId")
    public abstract void submit(long attemptId, int score, int correct, int total, int durationSec, long now);

    public List<ExamQuestion> listQuestions(ExamAttempt attempt) {
        return listQuestions(attempt.id(), attempt.test().id());
    }

    @TypeConverters(OptionsJson.class)
    @Query("SELECT q.id, q.number, q.passage, q.question, q.options_json AS options, "
            + "q.correct_index AS correctIndex, q.explanation, q.word_id AS wordId, "
            + "a.selected_index AS selectedIndex, COALESCE(a.flagged, 0) AS isFlagged FROM exam_questions q "
            + "LEFT JOIN exam_answers a ON a.question_id = q.id AND a.attempt_id = :attemptId "
            + "WHERE q.test_id = :testId ORDER BY q.number")
    abstract List<ExamQuestion> listQuestions(long attemptId, long testId);

    /**
     * {@code selectedIndex} null = chưa chọn. Khóa chính là (lượt, câu) nên ghi đè được.
     */
    public void saveAnswer(long attemptId, long questionId, Integer selectedIndex, boolean isFlagged) {
        ExamAnswerEntity answer = new ExamAnswerEntity();
        answer.attemptId = attemptId;
        answer.questionId = questionId;
        answer.selectedIndex = selectedIndex;
        answer.flagged = isFlagged;
        replace(answer);
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract void replace(ExamAnswerEntity answer);

    // Ghi đề có sẵn và lượt thi kéo từ máy chủ.

    @Query("SELECT * FROM exam_tests WHERE code = :code")
    public abstract ExamTestEntity findTestRow(String code);

    @Insert
    public abstract long insert(ExamTestEntity test);

    @Update
    public abstract void update(ExamTestEntity test);

    @Query("SELECT id FROM exam_questions WHERE test_id = :testId AND number = :number")
    public abstract Long findQuestionId(long testId, int number);

    @Insert
    public abstract void insert(ExamQuestionEntity question);

    @Update
    public abstract void update(ExamQuestionEntity question);

    @Query("DELETE FROM exam_questions WHERE test_id = :testId AND number NOT IN (:numbers)")
    public abstract void deleteQuestionsExcept(long testId, List<Integer> numbers);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public abstract long insertIfAbsent(ExamAttemptEntity attempt);

    private ExamAttempt toAttempt(ExamAttemptEntity row) {
        return row == null ? null : new ExamAttempt(row.id, row.uuid, findTestById(row.userId, row.testId),
                SUBMITTED.equals(row.status), row.startedAt, row.submittedAt == null ? 0 : row.submittedAt,
                orZero(row.score), orZero(row.correctCount), row.totalCount, orZero(row.durationSec));
    }

    private static int orZero(Integer value) {
        return value == null ? 0 : value;
    }
}
