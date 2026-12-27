package com.learninge.app.data.model;

import androidx.room.Embedded;
import androidx.room.Ignore;

import com.learninge.app.domain.rules.LeitnerScheduler;

/**
 * Từ kèm tiến độ của người dùng hiện tại; {@code box} null = Mới. {@code lapseCount} là số lần đã quên.
 */
public record WordItem(@Embedded Word word, Integer box, String nextReviewDate, boolean isFavorite, int lapseCount) {

    @Ignore
    public WordItem(Word word, Integer box, String nextReviewDate, boolean isFavorite) {
        this(word, box, nextReviewDate, isFavorite, 0);
    }

    public LeitnerScheduler.Status status() {
        return LeitnerScheduler.statusOf(box);
    }
}
