package com.learninge.app.data.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;

/**
 * Bảng {@code exam_answers}: lựa chọn của một câu trong lượt thi.
 */
@Entity(tableName = "exam_answers",
        primaryKeys = {"attempt_id", "question_id"},
        foreignKeys = {
                @ForeignKey(entity = ExamAttemptEntity.class, parentColumns = "id", childColumns = "attempt_id",
                        onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = ExamQuestionEntity.class, parentColumns = "id", childColumns = "question_id",
                        onDelete = ForeignKey.CASCADE)
        },
        indices = {
                @Index("question_id")
        })
public class ExamAnswerEntity {
    @ColumnInfo(name = "attempt_id")
    public long attemptId;

    @ColumnInfo(name = "question_id")
    public long questionId;

    @ColumnInfo(name = "selected_index")
    public Integer selectedIndex;

    @ColumnInfo(defaultValue = "0")
    public boolean flagged;
}
