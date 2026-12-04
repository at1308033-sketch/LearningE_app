package com.learninge.app.reminder;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import com.learninge.app.R;
import com.learninge.app.domain.rules.ReminderRules;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * Đặt / hủy báo thức nhắc học hằng ngày qua {@link AlarmManager}.
 * Mỗi lần chỉ đặt một báo thức chính xác cho lần kế tiếp; {@link ReminderReceiver} đặt lần sau khi báo thức reo.
 * Giờ nhắc lưu trong SharedPreferences "setup" (key "reminder", "reminder_time").
 */
public final class ReminderScheduler {

    public static final String CHANNEL_ID = "learninge_reminder";
    private static final int REQUEST_CODE = 7052;
    private static final String PREFS = "setup";
    private static final long WINDOW_MILLIS = 10 * 60 * 1_000;

    private ReminderScheduler() {}

    /** Tạo NotificationChannel (Android 8+). Gọi 1 lần trong Application.onCreate. */
    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, context.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription(context.getString(R.string.reminder_channel_description));
            context.getSystemService(NotificationManager.class)
                    .createNotificationChannel(channel);
        }
    }

    /** Đặt lại alarm theo SharedPreferences hiện tại. */
    public static void reschedule(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        boolean enabled = prefs.getBoolean("reminder", false);
        if (!enabled) {
            cancel(context);
            return;
        }
        LocalTime time = ReminderRules.parseTime(prefs.getString("reminder_time", "08:00"));
        schedule(context, time.getHour(), time.getMinute());
    }

    /**
     * Đặt báo thức cho lần nhắc kế tiếp vào giờ chỉ định. Dùng báo thức chính xác để nhắc đúng giờ (kể cả khi máy
     * đang ngủ); nếu hệ thống không cho thì dùng cửa sổ 10 phút.
     */
    public static void schedule(Context context, int hour, int minute) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = pendingIntent(context);
        LocalDateTime next = ReminderRules.nextTrigger(LocalDateTime.now(), LocalTime.of(hour, minute));
        long triggerAt = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            am.setWindow(AlarmManager.RTC_WAKEUP, triggerAt, WINDOW_MILLIS, pi);
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
        }
    }

    /**
     * Tắt hẳn nhắc học: ghi prefs "reminder" = false rồi hủy alarm, để {@link #reschedule} lúc khởi động
     * không đặt lại (dùng khi đăng xuất / xóa tài khoản).
     */
    public static void disable(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("reminder", false)
                .apply();
        cancel(context);
    }

    /** Hủy alarm đã đặt. */
    public static void cancel(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pendingIntent(context));
    }

    private static PendingIntent pendingIntent(Context context) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
