package com.learninge.app.reminder;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.util.Calendar;

/**
 * Đặt / hủy báo thức nhắc học hàng ngày qua {@link AlarmManager} (T-052, BR-030).
 * Giờ nhắc lưu trong SharedPreferences "setup" (key "reminder", "reminder_time").
 */
public final class ReminderScheduler {

    public static final String CHANNEL_ID = "learninge_reminder";
    private static final int REQUEST_CODE = 7052;
    private static final String PREFS = "setup";

    private ReminderScheduler() {}

    /** Tạo NotificationChannel (Android 8+). Gọi 1 lần trong Application.onCreate. */
    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Nhắc học hàng ngày",
                    NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Thông báo nhắc bạn học từ vựng mỗi ngày");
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
        String time = prefs.getString("reminder_time", "08:00");
        String[] parts = time.split(":");
        int hour = Integer.parseInt(parts[0]);
        int minute = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
        schedule(context, hour, minute);
    }

    /** Đặt alarm lặp hàng ngày vào giờ chỉ định. */
    public static void schedule(Context context, int hour, int minute) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = pendingIntent(context);

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, hour);
        cal.set(Calendar.MINUTE, minute);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        // Nếu giờ đã qua hôm nay → đặt cho ngày mai
        if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP,
                cal.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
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
