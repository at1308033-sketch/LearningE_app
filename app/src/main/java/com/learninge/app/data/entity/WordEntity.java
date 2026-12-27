package com.learninge.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Bảng {@code words}: từ vựng. {@code search_*} là bản bỏ dấu để tra cứu.
 * {@code ux_words_deck_term} chỉ tính từ chưa xóa, xem {@link com.learninge.app.data.db.DbConstraints}.
 */
@Entity(tableName = "words",
        foreignKeys = {
                @ForeignKey(entity = DeckEntity.class, parentColumns = "id", childColumns = "deck_id",
                        onDelete = ForeignKey.CASCADE)
        },
        indices = {
                @Index(value = "uuid", unique = true),
                @Index(name = "idx_words_deck", value = {"deck_id", "sort_order"}),
                @Index(name = "ux_words_deck_term", value = {"deck_id", "search_term"}, unique = true),
                @Index(name = "idx_words_search", value = "search_term"),
                @Index(name = "idx_words_dirty", value = "dirty")
        })
public class WordEntity extends SyncedEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String uuid = "";

    @ColumnInfo(name = "deck_id")
    public long deckId;

    @NonNull
    public String term = "";

    public String reading;

    @ColumnInfo(name = "part_of_speech")
    public String partOfSpeech;

    @NonNull
    @ColumnInfo(name = "meaning_vi")
    public String meaningVi = "";

    public String example;

    @ColumnInfo(name = "example_translation")
    public String exampleTranslation;

    @NonNull
    @ColumnInfo(name = "search_term")
    public String searchTerm = "";

    @ColumnInfo(name = "search_reading")
    public String searchReading;

    @ColumnInfo(name = "search_meaning")
    public String searchMeaning;

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    public int sortOrder;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(defaultValue = "0")
    public boolean deleted;
}
