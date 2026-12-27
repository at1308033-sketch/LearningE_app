package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code exam_tests}: đề thi có sẵn.
 */
@Entity(tableName = "exam_tests",
        indices = {
                @Index(value = "code", unique = true)
        })
public class ExamTestEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String code = "";

    @NonNull
    @ColumnInfo(name = "exam_tag")
    public String examTag = "";

    @NonNull
    public String title = "";

    @ColumnInfo(name = "part_label")
    public String partLabel;

    @ColumnInfo(name = "question_count")
    public int questionCount;

    @ColumnInfo(name = "duration_sec")
    public int durationSec;

    public String description;

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    public int sortOrder;

    @ColumnInfo(defaultValue = "0")
    public boolean retired;
}
