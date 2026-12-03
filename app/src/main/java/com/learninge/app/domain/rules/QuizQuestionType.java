package com.learninge.app.domain.rules;

/**
 * 5 dạng câu hỏi quiz chủ đề (BR-020). Thứ tự khai báo là thứ tự dùng khi xoay vòng dạng câu;
 * giá trị lưu DB là {@link #name()} của cột {@code quiz_answers.question_type}.
 */
public enum QuizQuestionType {
    /** Trắc nghiệm Anh → Việt: hiện từ, chọn nghĩa. */
    MCQ_TERM_MEANING,
    /** Trắc nghiệm Việt → Anh: hiện nghĩa, chọn từ. */
    MCQ_MEANING_TERM,
    /** Nghe chọn từ: UI phát âm từ, chọn từ đúng. */
    LISTEN,
    /** Điền từ vào câu ví dụ. */
    FILL,
    /** Sắp xếp các từ thành câu. */
    REORDER
}
