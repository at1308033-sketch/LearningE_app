package com.learninge.app.data.model;

/**
 * Từ kèm bộ và ngôn ngữ, cho màn Chi tiết từ.
 */
public record WordDetail(WordItem item, Deck deck, Language language) {
}
