package com.learninge.app.data.model;

/**
 * Tóm tắt một lượt làm quiz cho lịch sử và màn kết quả (SCR-14, SCR-15).
 */
public record QuizAttemptSummary(long id, long deckId, String deckName, String sourceType,
                                 int score, int correctCount, int totalCount,
                                 int durationSec, long createdAt) {
}
