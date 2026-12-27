package com.learninge.app.domain.rules;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Quy tắc nhắc học hằng ngày. Java thuần để test được trên JVM.
 */
public final class ReminderRules {

    public static final Duration WINDOW = Duration.ofMinutes(10);

    private ReminderRules() {
    }

    /**
     * Chỉ nhắc khi hôm nay chưa đạt mục tiêu hoặc còn thẻ đến hạn.
     */
    public static boolean shouldNotify(int learnedToday, int dailyGoal, int due) {
        return learnedToday < dailyGoal || due > 0;
    }

    /**
     * Khi đặt lịch mới, chọn lần đầu tiên sau thời điểm hiện tại.
     */
    public static LocalDateTime nextTrigger(LocalDateTime now, LocalTime at) {
        LocalDateTime today = now.toLocalDate().atTime(at.withSecond(0).withNano(0));
        return today.isAfter(now) ? today : today.plusDays(1);
    }

    /**
     * Giữ lần nhắc đang chờ, kể cả khi đã qua giờ hẹn do máy tiết kiệm pin.
     * Qua nửa đêm vẫn giữ lần nhắc còn trong khoảng 10 phút, ngoài ra chỉ khôi phục từ hôm nay.
     */
    public static LocalDateTime restoreTrigger(LocalDateTime now, LocalTime at, LocalDateTime pending) {
        if (pending == null || !pending.toLocalTime().equals(at)) {
            return nextTrigger(now, at);
        }
        if (pending.toLocalDate().isBefore(now.toLocalDate()) && now.isAfter(pending.plus(WINDOW))) {
            return now.toLocalDate().atTime(at);
        }
        return pending;
    }

    /** Kết quả khi báo thức reo: lần nhắc kế tiếp, và lần này có phải lần đang chờ (được phép báo) không. */
    public record Delivery(LocalDateTime next, boolean due) {
    }

    /**
     * Tính từ ngày đã hẹn để không đặt lại cùng một lần nhắc khi báo sớm, hoặc bỏ qua
     * giờ nhắc tối nay khi báo muộn qua nửa đêm.
     */
    public static Delivery afterAlarm(LocalDateTime now, LocalTime at, LocalDateTime pending) {
        // Báo trùng hoặc báo sớm trước nửa đêm thì vẫn giữ lịch ngày mai.
        if (pending != null && pending.toLocalDate().isAfter(now.toLocalDate())) {
            return new Delivery(pending, false);
        }
        LocalDateTime next = (pending == null ? now : pending).toLocalDate().plusDays(1).atTime(at);
        return new Delivery(next.isAfter(now) ? next : nextTrigger(now, at), true);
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
