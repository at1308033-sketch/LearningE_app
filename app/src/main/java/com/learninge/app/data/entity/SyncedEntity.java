package com.learninge.app.data.entity;

import androidx.room.ColumnInfo;

/**
 * Cột đồng bộ dùng chung: bản ghi mới tạo trên máy luôn chờ đẩy ({@code dirty = 1}).
 */
public abstract class SyncedEntity {
    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    @ColumnInfo(defaultValue = "1")
    public boolean dirty = true;

    @ColumnInfo(name = "server_seq")
    public Long serverSeq;
}
