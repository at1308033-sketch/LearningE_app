package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code content_version}: phiên bản nội dung có sẵn đã cài.
 */
@Entity(tableName = "content_version")
public class ContentVersionEntity {
    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "item_key")
    public String itemKey = "";

    public long version;

    @ColumnInfo(name = "installed_at")
    public long installedAt;
}
