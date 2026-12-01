package com.learninge.app.data.model;

import java.util.List;

/**
 * Chi tiết một lượt quiz gồm tóm tắt và danh sách câu trả lời sai.
 */
public record QuizAttemptDetail(QuizAttemptSummary summary, List<QuizWrongAnswer> wrongAnswers) {
}
