package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code exam_questions}: câu hỏi của đề thi; {@code options_json} là mảng bốn lựa chọn.
 */
@Entity(tableName = "exam_questions",
        foreignKeys = {
                @ForeignKey(entity = ExamTestEntity.class, parentColumns = "id", childColumns = "test_id",
                        onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = WordEntity.class, parentColumns = "id", childColumns = "word_id",
                        onDelete = ForeignKey.SET_NULL)
        },
        indices = {
                @Index(value = {"test_id", "number"}, unique = true),
                @Index("word_id")
        })
public class ExamQuestionEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "test_id")
    public long testId;

    public int number;

    public String passage;

    @NonNull
    public String question = "";

    @NonNull
    @ColumnInfo(name = "options_json")
    public String optionsJson = "";

    @ColumnInfo(name = "correct_index")
    public int correctIndex;

    public String explanation;

    @ColumnInfo(name = "word_id")
    public Long wordId;
}
