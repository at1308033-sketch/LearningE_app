package com.learninge.app.data.model;

import java.util.List;

/**
 * Phiên "Bắt đầu học" của Trang chủ: thẻ đến hạn trước, rồi từ mới của bộ đang học.
 */
public record TodaySession(List<WordDetail> due, List<WordDetail> fresh) {
}
