package com.learninge.app.data.model;

/**
 * Câu trả lời của người dùng trong một lượt quiz để lưu vào bảng {@code quiz_answers}.
 */
public record QuizAnswerInput(long wordId, String questionType, String prompt,
                              String userAnswer, String correctAnswer, boolean isCorrect) {
}
