package com.learninge.app.ui.study;

/**
 * Nguồn thẻ của màn Flashcard, là tham số điều hướng.
 */
public enum StudySource {
    NEW, REVIEW,
    /** Nút "Bắt đầu học" của Trang chủ: thẻ đến hạn rồi từ mới. */
    TODAY,
    /** Chip "N từ mới" của Trang chủ: chỉ phần từ mới của phiên hôm nay, có thể sang chủ đề kế tiếp. */
    TODAY_NEW,
    /** Nút "Ôn tập" của Chi tiết bộ: ôn riêng thẻ của bộ (sổ tay, bộ tự tạo, "Yêu thích"). */
    DECK_REVIEW
}
