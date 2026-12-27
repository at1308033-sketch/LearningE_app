package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code seed_meta}: dấu của lần nạp seed gần nhất.
 */
@Entity(tableName = "seed_meta")
public class SeedMetaEntity {
    @PrimaryKey
    @NonNull
    public String key = "";

    @NonNull
    public String value = "";
}
