package com.learninge.app.data.model;

/**
 * Câu trả lời sai trong một lượt quiz để hiển thị ở màn kết quả (màn Kết quả quiz).
 */
public record QuizWrongAnswer(long wordId, String prompt, String userAnswer, String correctAnswer) {
}
