package com.learninge.app.domain.rules;

import java.util.Locale;

/**
 * Quy tắc sao và mở khóa chủ đề (BR-072, BR-074). Java thuần.
 */
public final class TopicStars {

    private TopicStars() {
    }

    public static int stars(int mastered, int total) {
        if (total <= 0) {
            return 0;
        }
        if (mastered >= total) {
            return 3;
        }
        long m = mastered;
        long t = total;
        if (3 * m >= 2 * t) {
            return 2;
        }
        if (3 * m >= t) {
            return 1;
        }
        return 0;
    }

    public static boolean isUnlocked(String topicLevel, String userLevel) {
        int topicRank = rank(topicLevel, 0);
        int userRank = rank(userLevel, 1);
        return topicRank <= userRank;
    }

    private static int rank(String level, int fallback) {
        if (level == null) {
            return fallback;
        }
        switch (level.trim().toUpperCase(Locale.ROOT)) {
            case "A1":
                return 1;
            case "A2":
                return 2;
            case "B1":
                return 3;
            default:
                return fallback;
        }
    }
}
