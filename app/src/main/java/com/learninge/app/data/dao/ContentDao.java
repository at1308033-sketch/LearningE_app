package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.learninge.app.data.entity.ContentVersionEntity;
import com.learninge.app.data.entity.SeedMetaEntity;

/**
 * Bảng {@code content_version} và {@code seed_meta}: nội dung có sẵn đang ở phiên bản nào.
 */
@Dao
public interface ContentDao {

    /**
     * null nếu mục chưa cài.
     */
    @Query("SELECT version FROM content_version WHERE item_key = :key")
    Long findVersion(String key);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void saveVersion(ContentVersionEntity version);

    @Query("SELECT value FROM seed_meta WHERE key = :key")
    String findMeta(String key);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void saveMeta(SeedMetaEntity meta);
}
