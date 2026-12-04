package com.learninge.app.domain.rules;

/**
 * Nội dung người dùng nhập ở màn Thêm/sửa từ; trường tùy chọn có thể null.
 */
public record WordInput(String term, String reading, String meaning, String example, String exampleTranslation) {
}
