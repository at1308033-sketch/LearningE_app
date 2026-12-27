package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.learninge.app.data.entity.DeckEntity;
import com.learninge.app.data.model.DeckSummary;
import com.learninge.app.domain.rules.TextNormalizer;

import java.util.List;
import java.util.UUID;

/**
 * Bảng {@code decks}. Mọi truy vấn cho giao diện bỏ bộ đã xóa (tombstone).
 */
@Dao
public abstract class DeckDao {
    /**
     * Không loại trừ bộ nào khi kiểm tra trùng tên.
     */
    public static final long NONE = -1;

    private static final String SUMMARY = "SELECT d.id, d.uuid, d.code, d.owner_user_id AS ownerUserId, d.name, "
            + "d.description, d.language_code AS languageCode, d.level, d.icon, d.exam_tag AS examTag, "
            + "d.is_default AS isDefault, d.created_at AS createdAt, COUNT(w.id) AS total, "
            + "COALESCE(SUM(p.box = 5), 0) AS mastered, COALESCE(SUM(p.box < 5), 0) AS learning, "
            + "COALESCE(SUM(p.next_review_date <= :today), 0) AS due "
            + "FROM decks d LEFT JOIN words w ON w.deck_id = d.id AND w.deleted = 0 "
            + "LEFT JOIN card_progress p ON p.word_id = w.id AND p.user_id = :userId WHERE d.deleted = 0 AND ";
    private static final String GROUP = " GROUP BY d.id ORDER BY d.is_default DESC, d.sort_order, d.id";

    /**
     * Bộ có sẵn; {@code level}/{@code examTag} null = không lọc theo tiêu chí đó.
     */
    @Query(SUMMARY + "d.owner_user_id IS NULL AND (:level IS NULL OR d.level = :level) "
            + "AND (:examTag IS NULL OR d.exam_tag = :examTag)" + GROUP)
    public abstract List<DeckSummary> listBuiltin(long userId, String today, String level, String examTag);

    @Query(SUMMARY + "d.id = :deckId AND (d.owner_user_id IS NULL OR d.owner_user_id = :userId)" + GROUP)
    public abstract DeckSummary findSummary(long userId, String today, long deckId);

    /**
     * Bộ của người dùng, bộ mặc định đứng đầu.
     */
    @Query(SUMMARY + "d.owner_user_id = :userId" + GROUP)
    public abstract List<DeckSummary> listOwned(long userId, String today);

    /**
     * Id bộ mặc định "Sổ tay của tôi" của người dùng; {@link #NONE} nếu chưa có.
     */
    public long findDefaultDeckId(long userId) {
        Long id = findDefaultId(userId);
        return id == null ? NONE : id;
    }

    @Query("SELECT id FROM decks WHERE owner_user_id = :userId AND is_default = 1 AND deleted = 0 ORDER BY id LIMIT 1")
    abstract Long findDefaultId(long userId);

    @Query("SELECT EXISTS (SELECT 1 FROM decks WHERE owner_user_id = :userId AND name_norm = :nameNorm "
            + "AND deleted = 0 AND id <> :exceptId)")
    public abstract boolean existsName(long userId, String nameNorm, long exceptId);

    @Query("SELECT EXISTS (SELECT 1 FROM decks WHERE owner_user_id = :userId AND name_norm = :nameNorm "
            + "AND deleted = 0 AND uuid <> :exceptUuid)")
    public abstract boolean existsNameExcept(long userId, String nameNorm, String exceptUuid);

    /**
     * Kể cả bộ đã xóa; dùng khi ghi nội dung có sẵn và khi đồng bộ.
     */
    @Query("SELECT * FROM decks WHERE uuid = :uuid")
    public abstract DeckEntity findByUuid(String uuid);

    @Insert
    public abstract long insert(DeckEntity deck);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public abstract long insertIfAbsent(DeckEntity deck);

    @Update
    public abstract void update(DeckEntity deck);

    public long insert(long userId, String name, String description, String languageCode, long now) {
        DeckEntity deck = new DeckEntity();
        deck.uuid = UUID.randomUUID().toString();
        deck.ownerUserId = userId;
        deck.name = name;
        deck.nameNorm = TextNormalizer.normalize(name);
        deck.description = description;
        deck.languageCode = languageCode;
        deck.createdAt = now;
        deck.updatedAt = now;
        return insert(deck);
    }

    public void update(long deckId, String name, String description, String languageCode, long now) {
        updateContent(deckId, name, TextNormalizer.normalize(name), description, languageCode, now);
    }

    @Query("UPDATE decks SET name = :name, name_norm = :nameNorm, description = :description, "
            + "language_code = :languageCode, dirty = 1, updated_at = :now WHERE id = :deckId")
    abstract void updateContent(long deckId, String name, String nameNorm, String description, String languageCode,
                                long now);

    @Query("UPDATE decks SET deleted = 1, dirty = 1, updated_at = :now WHERE id = :deckId")
    public abstract void markDeleted(long deckId, long now);
}
