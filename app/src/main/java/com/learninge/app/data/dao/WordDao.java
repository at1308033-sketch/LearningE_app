package com.learninge.app.data.dao;

import androidx.annotation.Nullable;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.learninge.app.data.entity.WordEntity;
import com.learninge.app.data.model.WordItem;
import com.learninge.app.domain.rules.DeckRules;
import com.learninge.app.domain.rules.TextNormalizer;
import com.learninge.app.domain.rules.WordInput;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Bảng {@code words} kèm tiến độ và yêu thích của người dùng.
 */
@Dao
public abstract class WordDao {
    /**
     * Không loại trừ từ nào khi kiểm tra trùng.
     */
    public static final long NONE = -1;

    private static final String SELECT = "SELECT w.id, w.uuid, w.deck_id AS deckId, w.term, w.reading, "
            + "w.part_of_speech AS partOfSpeech, w.meaning_vi AS meaning, w.example, "
            + "w.example_translation AS exampleTranslation, p.box, p.next_review_date AS nextReviewDate, "
            + "f.word_id IS NOT NULL AS isFavorite, COALESCE(p.lapse_count, 0) AS lapseCount "
            + "FROM words w LEFT JOIN card_progress p ON p.word_id = w.id AND p.user_id = :userId "
            + "LEFT JOIN favorites f ON f.word_id = w.id AND f.user_id = :userId AND f.deleted = 0 "
            + "WHERE w.deleted = 0 AND ";
    private static final String MATCHES = "(w.search_term LIKE :like ESCAPE '\\' "
            + "OR w.search_term LIKE :likeRaw ESCAPE '\\' "
            + "OR w.search_reading LIKE :like ESCAPE '\\' "
            + "OR w.search_reading LIKE :likeRaw ESCAPE '\\' "
            + "OR w.search_meaning LIKE :like ESCAPE '\\') ";
    private static final String ACCESSIBLE_DECK = "EXISTS (SELECT 1 FROM decks d WHERE d.id = w.deck_id "
            + "AND d.deleted = 0 AND (d.owner_user_id IS NULL OR d.owner_user_id = :userId)) ";
    private static final String DUE_FIRST = "ORDER BY p.next_review_date, p.box, w.id LIMIT :limit";
    private static final String LOW_BOX_FIRST = "ORDER BY p.box, p.next_review_date, w.id LIMIT :limit";

    @Query(SELECT + "w.deck_id = :deckId ORDER BY w.sort_order, w.id")
    public abstract List<WordItem> listByDeck(long userId, long deckId);

    /**
     * Từ chưa học của bộ, theo thứ tự trong bộ.
     */
    @Query(SELECT + "w.deck_id = :deckId AND p.box IS NULL ORDER BY w.sort_order, w.id LIMIT :limit")
    public abstract List<WordItem> listNew(long userId, long deckId, int limit);

    /**
     * Từ của các bộ có sẵn cùng cấp độ (trừ bộ {@code exceptDeckId}), lấy ngẫu nhiên, dùng làm đáp án nhiễu.
     */
    @Query(SELECT + "w.deck_id <> :exceptDeckId AND w.deck_id IN (SELECT d.id FROM decks d "
            + "WHERE d.owner_user_id IS NULL AND d.deleted = 0 AND d.level = :level) ORDER BY RANDOM() LIMIT :limit")
    public abstract List<WordItem> listRandomByLevel(long userId, String level, long exceptDeckId, int limit);

    /**
     * Từ của các bộ có sẵn cùng ngôn ngữ (trừ bộ {@code exceptDeckId}), lấy ngẫu nhiên, dùng làm đáp án nhiễu
     * khi bộ hiện tại không có cấp độ (bộ tự tạo, Yêu thích).
     */
    @Query(SELECT + "w.deck_id <> :exceptDeckId AND w.deck_id IN (SELECT d.id FROM decks d "
            + "WHERE d.owner_user_id IS NULL AND d.deleted = 0 AND d.language_code = :languageCode) "
            + "ORDER BY RANDOM() LIMIT :limit")
    public abstract List<WordItem> listRandomByLanguage(long userId, String languageCode, long exceptDeckId, int limit);

    @Query(SELECT + "f.word_id IS NOT NULL ORDER BY f.created_at DESC, w.id")
    public abstract List<WordItem> listFavorites(long userId);

    @Query(SELECT + "f.word_id IS NOT NULL AND p.box IS NULL ORDER BY f.created_at, w.id LIMIT :limit")
    public abstract List<WordItem> listNewFavorites(long userId, int limit);

    /**
     * Thẻ đến hạn của một bộ, cùng thứ tự với {@link #listDue}.
     */
    @Query(SELECT + "w.deck_id = :deckId AND p.next_review_date <= :today " + DUE_FIRST)
    public abstract List<WordItem> listDueInDeck(long userId, long deckId, String today, int limit);

    @Query(SELECT + "f.word_id IS NOT NULL AND p.next_review_date <= :today " + DUE_FIRST)
    public abstract List<WordItem> listDueFavorites(long userId, String today, int limit);

    /**
     * Mọi thẻ đã học của một bộ, hộp thấp (dễ quên) trước: để ôn thêm khi bộ chưa có thẻ đến hạn.
     */
    @Query(SELECT + "w.deck_id = :deckId AND p.box IS NOT NULL " + LOW_BOX_FIRST)
    public abstract List<WordItem> listLearnedInDeck(long userId, long deckId, int limit);

    @Query(SELECT + "f.word_id IS NOT NULL AND p.box IS NOT NULL " + LOW_BOX_FIRST)
    public abstract List<WordItem> listLearnedFavorites(long userId, int limit);

    /**
     * Thẻ đến hạn: ngày ôn sớm nhất trước, rồi hộp thấp trước.
     */
    @Query(SELECT + "p.next_review_date <= :today " + DUE_FIRST)
    public abstract List<WordItem> listDue(long userId, String today, int limit);

    /**
     * null nếu từ không tồn tại hoặc thuộc bộ của người khác.
     */
    @Query(SELECT + "w.id = :wordId AND EXISTS (SELECT 1 FROM decks d WHERE d.id = w.deck_id AND d.deleted = 0 "
            + "AND (d.owner_user_id IS NULL OR d.owner_user_id = :userId))")
    public abstract WordItem findById(long userId, long wordId);

    /**
     * Tìm từ theo term/reading/nghĩa. Trả tối đa 50 kết quả, ưu tiên khớp term trước.
     */
    public List<WordItem> search(long userId, String query) {
        String like = likePattern(query);
        String likeRaw = rawLikePattern(query);
        if (like == null && likeRaw == null) {
            return new ArrayList<>();
        }
        return listMatches(userId, like != null ? like : likeRaw, likeRaw != null ? likeRaw : like);
    }

    /**
     * Màn Tra từ, chip "Yêu thích": tìm trong các từ người dùng đã đánh dấu tim.
     */
    public List<WordItem> searchFavorites(long userId, String query) {
        String like = likePattern(query);
        String likeRaw = rawLikePattern(query);
        if (like == null && likeRaw == null) {
            return new ArrayList<>();
        }
        return listFavoriteMatches(userId, like != null ? like : likeRaw, likeRaw != null ? likeRaw : like);
    }

    /**
     * Màn Tra từ, chip "Sổ tay": tìm trong một bộ cụ thể (bộ mặc định của người dùng).
     */
    public List<WordItem> searchInDeck(long userId, long deckId, String query) {
        String like = likePattern(query);
        String likeRaw = rawLikePattern(query);
        if (like == null && likeRaw == null) {
            return new ArrayList<>();
        }
        return listDeckMatches(userId, deckId, like != null ? like : likeRaw, likeRaw != null ? likeRaw : like);
    }

    @Query(SELECT + MATCHES + "AND " + ACCESSIBLE_DECK
            + "ORDER BY CASE WHEN w.search_term LIKE :like ESCAPE '\\' "
            + "OR w.search_term LIKE :likeRaw ESCAPE '\\' THEN 0 ELSE 1 END, w.id LIMIT 50")
    abstract List<WordItem> listMatches(long userId, String like, String likeRaw);

    @Query(SELECT + "f.word_id IS NOT NULL AND " + ACCESSIBLE_DECK + "AND " + MATCHES
            + "ORDER BY f.created_at DESC, w.id LIMIT 50")
    abstract List<WordItem> listFavoriteMatches(long userId, String like, String likeRaw);

    @Query(SELECT + "w.deck_id = :deckId AND EXISTS (SELECT 1 FROM decks d WHERE d.id = w.deck_id AND d.deleted = 0) "
            + "AND " + MATCHES + "ORDER BY w.sort_order, w.id LIMIT 50")
    abstract List<WordItem> listDeckMatches(long userId, long deckId, String like, String likeRaw);

    /**
     * Escape các ký tự đại diện {@code \}, {@code %}, {@code _} cho mệnh đề {@code LIKE ... ESCAPE '\'}.
     */
    public static String escapeLike(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    /**
     * Mẫu LIKE đã bỏ dấu và escape ký tự đại diện; null nếu từ khoá rỗng.
     */
    static String likePattern(String query) {
        String key = TextNormalizer.stripMarks(query == null ? "" : query);
        return key.isEmpty() ? null : "%" + escapeLike(key) + "%";
    }

    /**
     * Mẫu LIKE giữ dấu theo NFKC (cho tiếng Nhật/Trung/Hàn có dakuten/handakuten); null nếu từ khoá rỗng.
     */
    static String rawLikePattern(String query) {
        String key = TextNormalizer.searchKey(query == null ? "" : query, "ja");
        return key.isEmpty() ? null : "%" + escapeLike(key) + "%";
    }

    @Query("SELECT EXISTS (SELECT 1 FROM words WHERE deck_id = :deckId AND search_term = :searchTerm "
            + "AND deleted = 0 AND id <> :exceptId)")
    public abstract boolean existsTerm(long deckId, String searchTerm, long exceptId);

    /**
     * Tìm phiên âm (reading) của từ tiếng Anh trong bảng {@code words} cục bộ.
     */
    @Nullable
    public String findEnglishReading(@Nullable String term) {
        if (term == null || term.trim().isEmpty()) {
            return null;
        }
        String reading = findReading(term.trim());
        return reading == null || reading.trim().isEmpty() ? null : reading.trim();
    }

    @Query("SELECT w.reading FROM words w INNER JOIN decks d ON d.id = w.deck_id "
            + "WHERE w.deleted = 0 AND d.deleted = 0 AND d.language_code = 'en' "
            + "AND LOWER(TRIM(w.term)) = LOWER(:term) AND w.reading IS NOT NULL AND TRIM(w.reading) != '' LIMIT 1")
    abstract String findReading(String term);

    /**
     * Thêm vào cuối bộ.
     */
    public long insert(long deckId, WordInput input, String languageCode, long now) {
        return insert(create(deckId, input, languageCode, nextSortOrder(deckId), now));
    }

    /**
     * Cho nhập hàng loạt: trùng từ trong bộ thì bỏ qua (dựa trên index duy nhất). Trả số từ đã thêm.
     */
    public int insertAllIfAbsent(long deckId, List<WordInput> inputs, String languageCode, long now) {
        int sortOrder = nextSortOrder(deckId);
        List<WordEntity> rows = new ArrayList<>();
        for (WordInput input : inputs) {
            rows.add(create(deckId, input, languageCode, sortOrder++, now));
        }
        int inserted = 0;
        for (long id : insertIfAbsent(rows)) {
            if (id != -1) {
                inserted++;
            }
        }
        return inserted;
    }

    @Insert
    public abstract long insert(WordEntity word);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract long[] insertIfAbsent(List<WordEntity> words);

    @Update
    public abstract void update(WordEntity word);

    /**
     * Kể cả từ đã xóa; dùng khi ghi nội dung có sẵn và khi đồng bộ.
     */
    @Query("SELECT * FROM words WHERE uuid = :uuid")
    public abstract WordEntity findByUuid(String uuid);

    @Query("SELECT * FROM words WHERE deck_id = :deckId AND search_term = :searchTerm AND deleted = 0 "
            + "AND uuid <> :exceptUuid")
    public abstract WordEntity findDuplicate(long deckId, String searchTerm, String exceptUuid);

    @Query("SELECT w.id FROM words w JOIN decks d ON d.id = w.deck_id "
            + "WHERE d.code = :deckCode AND w.search_term = :searchTerm AND w.deleted = 0")
    public abstract Long findIdInBuiltin(String deckCode, String searchTerm);

    public void update(long wordId, WordInput input, String languageCode, long now) {
        WordEntity word = findRow(wordId);
        if (word != null) {
            fill(word, input, languageCode, now);
            update(word);
        }
    }

    @Query("SELECT * FROM words WHERE id = :wordId")
    abstract WordEntity findRow(long wordId);

    @Query("UPDATE words SET deleted = 1, dirty = 1, updated_at = :now WHERE id = :wordId")
    public abstract void markDeleted(long wordId, long now);

    @Query("UPDATE words SET deleted = 1, dirty = 1, updated_at = :now WHERE deck_id = :deckId AND deleted = 0")
    public abstract void markDeletedByDeck(long deckId, long now);

    /**
     * Ẩn mọi từ của bộ có sẵn trước khi ghi bản mới; không chờ đẩy vì bộ có sẵn chỉ đọc.
     */
    @Query("UPDATE words SET deleted = 1 WHERE deck_id = :deckId")
    public abstract void hideByDeck(long deckId);

    @Query("SELECT COALESCE(MAX(sort_order), 0) + 1 FROM words WHERE deck_id = :deckId")
    abstract int nextSortOrder(long deckId);

    private WordEntity create(long deckId, WordInput input, String languageCode, int sortOrder,
                                     long now) {
        WordEntity word = new WordEntity();
        word.uuid = UUID.randomUUID().toString();
        word.deckId = deckId;
        word.sortOrder = sortOrder;
        word.createdAt = now;
        fill(word, input, languageCode, now);
        return word;
    }

    private static void fill(WordEntity word, WordInput input, String languageCode, long now) {
        word.term = DeckRules.clean(input.term());
        word.reading = DeckRules.clean(input.reading());
        word.meaningVi = DeckRules.clean(input.meaning());
        word.example = DeckRules.clean(input.example());
        word.exampleTranslation = DeckRules.clean(input.exampleTranslation());
        word.searchTerm = TextNormalizer.searchKey(word.term, languageCode);
        word.searchReading = word.reading == null ? null : TextNormalizer.stripMarks(word.reading);
        word.searchMeaning = TextNormalizer.stripMarks(word.meaningVi);
        word.dirty = true;
        word.updatedAt = now;
    }
}
