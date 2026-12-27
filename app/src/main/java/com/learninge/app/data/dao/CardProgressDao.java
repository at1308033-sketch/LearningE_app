package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.learninge.app.data.entity.CardProgressEntity;

import java.time.LocalDate;

/**
 * Bảng {@code card_progress}. Thẻ của từ đã xóa không được tính.
 */
@Dao
public abstract class CardProgressDao {
    private static final String COUNT_LIVE = "SELECT COUNT(*) FROM card_progress p "
            + "JOIN words w ON w.id = p.word_id AND w.deleted = 0 WHERE p.user_id = :userId AND ";

    /**
     * Số thẻ đến hạn.
     */
    @Query(COUNT_LIVE + "p.next_review_date <= :today")
    public abstract int countDue(long userId, String today);

    /**
     * Số từ mới đã học trong ngày, so với mục tiêu hằng ngày.
     */
    @Query(COUNT_LIVE + "p.first_learned_date = :day")
    public abstract int countLearnedOn(long userId, String day);

    /**
     * Hộp hiện tại, null = thẻ Mới.
     */
    @Query("SELECT box FROM card_progress WHERE user_id = :userId AND word_id = :wordId")
    public abstract Integer findBox(long userId, long wordId);

    @Query("SELECT * FROM card_progress WHERE user_id = :userId AND word_id = :wordId")
    public abstract CardProgressEntity find(long userId, long wordId);

    @Insert
    public abstract long insert(CardProgressEntity card);

    @Update
    public abstract void update(CardProgressEntity card);

    /**
     * Không UPSERT: UPDATE, 0 dòng thì INSERT; nơi gọi mở giao dịch. {@code forgotten} cộng 1 vào số lần quên.
     */
    public void save(long userId, long wordId, int box, LocalDate nextReview, LocalDate today, long now,
                     boolean forgotten) {
        int lapse = forgotten ? 1 : 0;
        if (review(userId, wordId, box, nextReview.toString(), lapse, now) > 0) {
            return;
        }
        CardProgressEntity card = new CardProgressEntity();
        card.userId = userId;
        card.wordId = wordId;
        card.box = box;
        card.nextReviewDate = nextReview.toString();
        card.firstLearnedDate = today.toString();
        card.lastReviewedAt = now;
        card.reviewCount = 1;
        card.lapseCount = lapse;
        card.updatedAt = now;
        insert(card);
    }

    @Query("UPDATE card_progress SET box = :box, next_review_date = :nextReview, last_reviewed_at = :now, "
            + "review_count = review_count + 1, lapse_count = lapse_count + :lapse, updated_at = :now, dirty = 1 "
            + "WHERE user_id = :userId AND word_id = :wordId")
    abstract int review(long userId, long wordId, int box, String nextReview, int lapse, long now);
}
