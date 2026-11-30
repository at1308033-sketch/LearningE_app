package com.learninge.app.reminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Đặt lại alarm nhắc học sau khi máy khởi động lại (T-052).
 * Vì AlarmManager bị xóa khi tắt máy, receiver này khôi phục lịch nhắc.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            ReminderScheduler.reschedule(context);
        }
    }
}
