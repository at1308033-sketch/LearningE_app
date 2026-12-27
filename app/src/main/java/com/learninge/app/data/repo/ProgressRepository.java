package com.learninge.app.data.repo;

import com.learninge.app.data.dao.SettingsDao;
import com.learninge.app.data.dao.StudyLogDao;
import com.learninge.app.data.db.AppDatabase;
import com.learninge.app.data.model.ActivityType;
import com.learninge.app.domain.rules.StreakCalculator;
import com.learninge.app.domain.rules.StreakCalculator.Streak;

import java.time.LocalDate;

/**
 * Ghi hoạt động học và chuỗi ngày trong một giao dịch.
 */
public final class ProgressRepository {
    private final AppDatabase database;
    private final StudyLogDao studyLog;
    private final SettingsDao settings;

    public ProgressRepository(AppDatabase database) {
        this.database = database;
        studyLog = database.studyLogDao();
        settings = database.settingsDao();
    }

    public Streak record(long userId, ActivityType type, String refUuid, LocalDate day, long now) {
        return database.runInTransaction(() -> {
            studyLog.insert(userId, type, refUuid, day, now);
            return refreshStreak(userId);
        });
    }

    /**
     * Tính lại chuỗi từ toàn bộ nhật ký (cũng gọi sau mỗi lần kéo dữ liệu).
     */
    public Streak refreshStreak(long userId) {
        Streak streak = streakOf(userId);
        settings.saveStreak(userId, streak);
        return streak;
    }

    public Streak streakOf(long userId) {
        return StreakCalculator.of(studyLog.listDays(userId));
    }

    public Long findLastDeckId(long userId) {
        return studyLog.findLastDeckId(userId);
    }
}
