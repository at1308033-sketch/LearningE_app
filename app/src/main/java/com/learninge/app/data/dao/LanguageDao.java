package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Upsert;

import com.learninge.app.data.entity.LanguageEntity;
import com.learninge.app.data.model.Language;

import java.util.List;

/**
 * Bảng {@code languages}.
 */
@Dao
public interface LanguageDao {

    @Query("SELECT code, name_vi AS name, tts_locale AS ttsLocale, reading_label AS readingLabel FROM languages "
            + "ORDER BY sort_order")
    List<Language> listAll();

    @Upsert
    void save(LanguageEntity language);
}
