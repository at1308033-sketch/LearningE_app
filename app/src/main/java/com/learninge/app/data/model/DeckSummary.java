package com.learninge.app.data.model;

import androidx.room.Embedded;

/**
 * Bộ từ kèm số từ theo trạng thái và số thẻ đến hạn của người dùng hiện tại.
 */
public record DeckSummary(@Embedded Deck deck, int total, int mastered, int learning, int due) {

    public int newWords() {
        return total - mastered - learning;
    }
}
