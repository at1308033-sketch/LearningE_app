package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code decks}: bộ từ. {@code owner_user_id} null là bộ có sẵn, chỉ đọc.
 * {@code ux_decks_owner_name} chỉ tính bộ chưa xóa, xem {@link com.learninge.app.data.db.DbConstraints}.
 */
@Entity(tableName = "decks",
        foreignKeys = {
                @ForeignKey(entity = UserEntity.class, parentColumns = "id", childColumns = "owner_user_id",
                        onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = LanguageEntity.class, parentColumns = "code", childColumns = "language_code")
        },
        indices = {
                @Index(value = "uuid", unique = true),
                @Index(value = "code", unique = true),
                @Index("language_code"),
                @Index(name = "idx_decks_owner", value = {"owner_user_id", "sort_order"}),
                @Index(name = "ux_decks_owner_name", value = {"owner_user_id", "name_norm"}, unique = true),
                @Index(name = "idx_decks_dirty", value = "dirty")
        })
public class DeckEntity extends SyncedEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String uuid = "";

    public String code;

    @ColumnInfo(name = "owner_user_id")
    public Long ownerUserId;

    @NonNull
    public String name = "";

    @NonNull
    @ColumnInfo(name = "name_norm")
    public String nameNorm = "";

    public String description;

    @NonNull
    @ColumnInfo(name = "language_code")
    public String languageCode = "";

    public String level;

    public String icon;

    @ColumnInfo(name = "exam_tag")
    public String examTag;

    @ColumnInfo(name = "is_default", defaultValue = "0")
    public boolean isDefault;

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    public int sortOrder;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(defaultValue = "0")
    public boolean deleted;
}
