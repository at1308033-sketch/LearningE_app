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
 * Lưu lần nhắc đang chờ trong SharedPreferences "setup" để khôi phục khi máy khởi động lại.
 */
public final class ReminderScheduler {

    public static final String CHANNEL_ID = "learninge_reminder";
    private static final int REQUEST_CODE = 7052;
    private static final String PREFS = "setup";
    private static final String PENDING = "reminder_pending";
    private static final long WINDOW_MILLIS = ReminderRules.WINDOW.toMillis();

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

    /** Khôi phục lịch nhắc theo cài đặt hiện tại. */
    public static synchronized void reschedule(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean("reminder", false)) {
            cancel(context);
            return;
        }
        LocalTime time = ReminderRules.parseTime(prefs.getString("reminder_time", "08:00"));
        schedule(context, time.getHour(), time.getMinute());
    }

    public static synchronized void schedule(Context context, int hour, int minute) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        LocalDateTime next = ReminderRules.restoreTrigger(LocalDateTime.now(), LocalTime.of(hour, minute),
                pendingTrigger(prefs));
        schedule(context, next, prefs);
    }

    /** Đặt lần kế tiếp và cho biết đây có được phép báo không (báo thức trùng thì không). */
    static synchronized boolean onAlarm(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean("reminder", false)) {
            cancel(context);
            return false;
        }
        LocalTime time = ReminderRules.parseTime(prefs.getString("reminder_time", "08:00"));
        ReminderRules.Delivery delivery = ReminderRules.afterAlarm(LocalDateTime.now(), time, pendingTrigger(prefs));
        schedule(context, delivery.next(), prefs);
        return delivery.due();
    }

    private static LocalDateTime pendingTrigger(SharedPreferences prefs) {
        String saved = prefs.getString(PENDING, null);
        return saved == null ? null : LocalDateTime.parse(saved);
    }

    /** Đặt một báo thức trong khoảng 10 phút từ giờ hẹn. Máy ở chế độ Doze có thể báo muộn hơn. */
    private static void schedule(Context context, LocalDateTime next, SharedPreferences prefs) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = pendingIntent(context);
        long triggerAt = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        am.setWindow(AlarmManager.RTC_WAKEUP, triggerAt, WINDOW_MILLIS, pi);
        prefs.edit().putString(PENDING, next.toString()).apply();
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

    /** Hủy báo thức và xóa lịch nhắc đã lưu. */
    public static synchronized void cancel(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pendingIntent(context));
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(PENDING).apply();
    }

    private static PendingIntent pendingIntent(Context context) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
