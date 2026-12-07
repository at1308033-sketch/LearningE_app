package com.learninge.app.data.repo;

import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.learninge.app.data.dao.DeckDao;
import com.learninge.app.data.dao.WordDao;
import com.learninge.app.data.db.DatabaseHelper;

import java.util.Locale;
import java.util.function.Supplier;

/**
 * Các thao tác bộ từ cần giao dịch hoặc tổng hợp dữ liệu cục bộ + asset từ điển.
 */
public final class DeckRepository {
    public interface LocalPhoneticLookup {
        @Nullable
        String findReading(String term);
    }

    @Nullable
    private final DatabaseHelper database;
    @Nullable
    private final DeckDao decks;
    @Nullable
    private final WordDao words;
    @Nullable
    private final LocalPhoneticLookup localPhoneticLookup;
    @Nullable
    private final AssetPhoneticDataSource assetPhonetics;

    public DeckRepository(DatabaseHelper database) {
        this(database, null);
    }

    public DeckRepository(DatabaseHelper database, @Nullable AssetPhoneticDataSource assetPhonetics) {
        this.database = database;
        this.decks = new DeckDao(database);
        this.words = new WordDao(database);
        this.localPhoneticLookup = this.words::findEnglishReading;
        this.assetPhonetics = assetPhonetics;
    }

    @VisibleForTesting
    DeckRepository(
            @Nullable LocalPhoneticLookup localPhoneticLookup,
            @Nullable AssetPhoneticDataSource assetPhonetics) {
        this.database = null;
        this.decks = null;
        this.words = null;
        this.localPhoneticLookup = localPhoneticLookup;
        this.assetPhonetics = assetPhonetics;
    }

    /**
     * Tra cứu phiên âm IPA cho từ tiếng Anh theo thứ tự offline-first:
     * (1) bảng {@code words} trong {@code learninge.db} -> (2) {@link AssetPhoneticDataSource} -> (3) {@code null}.
     */
    @Nullable
    public String findEnglishPhonetic(@Nullable String rawWord) {
        if (rawWord == null) {
            return null;
        }
        String word = rawWord.trim().toLowerCase(Locale.ROOT);
        if (word.isEmpty()) {
            return null;
        }
        try {
            if (localPhoneticLookup != null) {
                String local = localPhoneticLookup.findReading(word);
                if (local != null && !local.trim().isEmpty()) {
                    return local.trim();
                }
            }
        } catch (RuntimeException ignored) {
            // Bỏ qua lỗi đọc CSDL cục bộ để fallback sang từ điển asset.
        }
        if (assetPhonetics != null) {
            String fromAsset = assetPhonetics.find(word);
            if (fromAsset != null && !fromAsset.trim().isEmpty()) {
                return fromAsset.trim();
            }
        }
        return null;
    }

    /**
     * Xóa bộ là đánh dấu xóa bộ và mọi từ; tiến độ của các từ đó tự hết hiệu lực.
     */
    public void delete(long deckId, long now) {
        inTransaction(() -> {
            if (words != null && decks != null) {
                words.markDeletedByDeck(deckId, now);
                decks.markDeleted(deckId, now);
            }
            return null;
        });
    }

    /**
     * Kiểm tra và ghi trong cùng giao dịch để hai lần bấm không tạo bản trùng.
     */
    public <T> T inTransaction(Supplier<T> body) {
        if (database == null) {
            throw new IllegalStateException("DatabaseHelper is required for transactions");
        }
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            T result = body.get();
            db.setTransactionSuccessful();
            return result;
        } finally {
            db.endTransaction();
        }
    }
}
