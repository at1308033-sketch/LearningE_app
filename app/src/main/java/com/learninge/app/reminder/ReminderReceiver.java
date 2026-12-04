package com.learninge.app.reminder;

import android.Manifest;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.learninge.app.LearningEApp;
import com.learninge.app.R;
import com.learninge.app.core.Result;
import com.learninge.app.core.ServiceLocator;
import com.learninge.app.data.model.TodaySummary;
import com.learninge.app.domain.rules.ReminderRules;
import com.learninge.app.ui.auth.AuthActivity;
import com.learninge.app.ui.main.MainActivity;

/**
 * Nhận báo thức từ {@link ReminderScheduler}: đặt báo thức cho ngày mai, rồi hiện thông báo nhắc học nếu cần.
 */
public class ReminderReceiver extends BroadcastReceiver {

    private static final int NOTIFICATION_ID = 7052;
    private static final String PREFS_SETUP = "setup";

    @Override
    public void onReceive(Context context, Intent intent) {
        // Báo thức chỉ đặt một lần: đặt lần kế tiếp trước (reschedule tự hủy nếu nhắc học đã tắt).
        ReminderScheduler.reschedule(context);
        // Nhắc học đã tắt (thiếu quyền, khách, người dùng tắt) thì không báo.
        if (!isReminderEnabled(context) || !canNotify(context)) {
            return;
        }
        Context app = context.getApplicationContext();
        PendingResult pending = goAsync();
        try {
            ServiceLocator services = LearningEApp.services(app);
            services.executors().dbRead().execute(() -> {
                try {
                    if (shouldNotify(services)) {
                        notifyNow(app);
                    }
                } catch (RuntimeException ignored) {
                    // Quyền bị thu hồi hoặc lỗi hệ thống: bỏ qua lần nhắc này.
                } finally {
                    pending.finish();
                }
            });
        } catch (RuntimeException failed) {
            // Không đọc được dịch vụ/CSDL thì bỏ qua lần nhắc này.
            pending.finish();
        }
    }

    /**
     * Chỉ nhắc khi hôm nay chưa đạt mục tiêu hoặc còn thẻ đến hạn.
     */
    private static boolean shouldNotify(ServiceLocator services) {
        try {
            if (!services.sessionStore().hasSession()) {
                return false;
            }
            Result<TodaySummary> today = services.progressService().today();
            if (!today.isOk() || today.value == null) {
                return false;
            }
            TodaySummary summary = today.value;
            return ReminderRules.shouldNotify(summary.learnedToday(), summary.dailyGoal(), summary.due());
        } catch (RuntimeException failed) {
            return false;
        }
    }

    private static boolean canNotify(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private static boolean isReminderEnabled(Context context) {
        return context.getSharedPreferences(PREFS_SETUP, Context.MODE_PRIVATE)
                .getBoolean("reminder", false);
    }

    private static void notifyNow(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        // Bấm thông báo: vào màn chính nếu đã có phiên, không thì vào màn đăng nhập.
        boolean hasSession = LearningEApp.services(context).sessionStore().hasSession();
        Intent tap = new Intent(context, hasSession ? MainActivity.class : AuthActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(context, 0, tap,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context,
                ReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(context.getString(R.string.reminder_notif_title))
                .setContentText(context.getString(R.string.reminder_notif_body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi);

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build());
    }
}
