package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code users}: hồ sơ của tài khoản đã đăng nhập trên máy.
 */
@Entity(tableName = "users",
        indices = {
                @Index(value = "server_uuid", unique = true),
                @Index(value = "email", unique = true)
        })
public class UserEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    @ColumnInfo(name = "server_uuid")
    public String serverUuid = "";

    @NonNull
    public String email = "";

    @NonNull
    public String nickname = "";

    @NonNull
    @ColumnInfo(name = "display_name")
    public String displayName = "";

    @ColumnInfo(defaultValue = "0")
    public boolean onboarded;

    @ColumnInfo(name = "created_at")
    public long createdAt;
}
