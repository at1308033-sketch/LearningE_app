package com.learninge.app.domain.rules;

/**
 * Chấm câu trả lời quiz (BR-022, BR-025). Java thuần, không Android, không DB.
 */
public final class AnswerChecker {

    private AnswerChecker() {
    }

    /**
     * Trắc nghiệm và nghe: UI gửi đúng chuỗi lựa chọn đã chọn nên so khớp chính xác.
     * Điền từ: bỏ khoảng trắng đầu/cuối, không phân biệt hoa thường. Sắp xếp câu: ghép token,
     * chuẩn hoá khoảng trắng rồi so không phân biệt hoa thường. Null/rỗng luôn sai.
     */
    public static boolean isCorrect(QuizQuestionType type, String userAnswer, QuizGenerator.Question question) {
        if (type == null || question == null || question.answer() == null
                || userAnswer == null || userAnswer.isBlank()) {
            return false;
        }
        String expected = question.answer();
        switch (type) {
            case FILL:
                return userAnswer.strip().equalsIgnoreCase(expected.strip());
            case REORDER:
                return QuizGenerator.collapse(userAnswer).equalsIgnoreCase(QuizGenerator.collapse(expected));
            case MCQ_TERM_MEANING:
            case MCQ_MEANING_TERM:
            case LISTEN:
            default:
                return expected.equals(userAnswer);
        }
    }
}
