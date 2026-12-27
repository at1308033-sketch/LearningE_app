package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code quiz_answers}: câu trả lời của một lượt quiz.
 */
@Entity(tableName = "quiz_answers",
        foreignKeys = {
                @ForeignKey(entity = QuizAttemptEntity.class, parentColumns = "id", childColumns = "attempt_id",
                        onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = WordEntity.class, parentColumns = "id", childColumns = "word_id",
                        onDelete = ForeignKey.SET_NULL)
        },
        indices = {
                @Index(name = "idx_quiz_answers_attempt", value = "attempt_id"),
                @Index("word_id")
        })
public class QuizAnswerEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "attempt_id")
    public long attemptId;

    @NonNull
    @ColumnInfo(name = "question_type")
    public String questionType = "";

    @ColumnInfo(name = "word_id")
    public Long wordId;

    @NonNull
    public String prompt = "";

    @NonNull
    @ColumnInfo(name = "user_answer")
    public String userAnswer = "";

    @NonNull
    @ColumnInfo(name = "correct_answer")
    public String correctAnswer = "";

    @ColumnInfo(name = "is_correct", defaultValue = "0")
    public boolean isCorrect;
}
