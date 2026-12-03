package com.learninge.app.domain.rules;

/**
 * BR-030: nhắc học chỉ hiện khi hôm nay chưa đạt mục tiêu hoặc còn thẻ đến hạn.
 */
public final class ReminderRules {

    private ReminderRules() {
    }

    public static boolean shouldNotify(int learnedToday, int dailyGoal, int due) {
        return learnedToday < dailyGoal || due > 0;
    }
}
