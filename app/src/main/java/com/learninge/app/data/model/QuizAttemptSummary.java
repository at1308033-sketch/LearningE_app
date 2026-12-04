package com.learninge.app.data.model;

/**
 * Tóm tắt một lượt làm quiz cho lịch sử và màn kết quả (màn Kết quả quiz và Lịch sử quiz).
 */
public record QuizAttemptSummary(long id, long deckId, String deckName, String sourceType,
                                 int score, int correctCount, int totalCount,
                                 int durationSec, long createdAt) {
}
