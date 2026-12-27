package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code languages}: ngôn ngữ học.
 */
@Entity(tableName = "languages")
public class LanguageEntity {
    @PrimaryKey
    @NonNull
    public String code = "";

    @NonNull
    @ColumnInfo(name = "name_vi")
    public String nameVi = "";

    @NonNull
    @ColumnInfo(name = "tts_locale")
    public String ttsLocale = "";

    @NonNull
    @ColumnInfo(name = "reading_label")
    public String readingLabel = "";

    @ColumnInfo(name = "sort_order")
    public int sortOrder;
}
