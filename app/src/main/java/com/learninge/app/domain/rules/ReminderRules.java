package com.learninge.app.domain.rules;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Quy tắc nhắc học hằng ngày. Java thuần để test được trên JVM.
 */
public final class ReminderRules {

    private ReminderRules() {
    }

    /**
     * Chỉ nhắc khi hôm nay chưa đạt mục tiêu hoặc còn thẻ đến hạn.
     */
    public static boolean shouldNotify(int learnedToday, int dailyGoal, int due) {
        return learnedToday < dailyGoal || due > 0;
    }

    /**
     * Lần nhắc kế tiếp: giờ đã chọn của hôm nay, hoặc của ngày mai nếu giờ đó đã qua (kể cả đúng bằng bây giờ,
     * để lúc báo thức vừa reo thì lần kế tiếp là ngày mai).
     */
    public static LocalDateTime nextTrigger(LocalDateTime now, LocalTime at) {
        LocalDateTime today = now.toLocalDate().atTime(at.withSecond(0).withNano(0));
        return today.isAfter(now) ? today : today.plusDays(1);
    }

    /**
     * Đọc giờ dạng "HH:mm"; sai định dạng thì dùng 08:00.
     */
    public static LocalTime parseTime(String text) {
        try {
            String[] parts = text.trim().split(":");
            int hour = Integer.parseInt(parts[0]);
            int minute = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
            return LocalTime.of(hour, minute);
        } catch (RuntimeException invalid) {
            return LocalTime.of(8, 0);
        }
    }
}
