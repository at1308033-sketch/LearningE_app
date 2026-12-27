package com.learninge.app.data.db;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.learninge.app.data.dao.CardProgressDao;
import com.learninge.app.data.dao.ContentDao;
import com.learninge.app.data.dao.DeckDao;
import com.learninge.app.data.dao.ExamDao;
import com.learninge.app.data.dao.FavoriteDao;
import com.learninge.app.data.dao.LanguageDao;
import com.learninge.app.data.dao.LeaderboardCacheDao;
import com.learninge.app.data.dao.QuizAttemptDao;
import com.learninge.app.data.dao.SettingsDao;
import com.learninge.app.data.dao.StatisticsDao;
import com.learninge.app.data.dao.StudyLogDao;
import com.learninge.app.data.dao.SyncOutboxDao;
import com.learninge.app.data.dao.SyncStateDao;
import com.learninge.app.data.dao.UserDao;
import com.learninge.app.data.dao.WordDao;
import com.learninge.app.data.dao.XpDao;
import com.learninge.app.data.entity.CardProgressEntity;
import com.learninge.app.data.entity.ContentVersionEntity;
import com.learninge.app.data.entity.DeckEntity;
import com.learninge.app.data.entity.ExamAnswerEntity;
import com.learninge.app.data.entity.ExamAttemptEntity;
import com.learninge.app.data.entity.ExamQuestionEntity;
import com.learninge.app.data.entity.ExamTestEntity;
import com.learninge.app.data.entity.FavoriteEntity;
import com.learninge.app.data.entity.LanguageEntity;
import com.learninge.app.data.entity.LeaderboardCacheEntity;
import com.learninge.app.data.entity.QuizAnswerEntity;
import com.learninge.app.data.entity.QuizAttemptEntity;
import com.learninge.app.data.entity.SeedMetaEntity;
import com.learninge.app.data.entity.SettingsEntity;
import com.learninge.app.data.entity.StudyLogEntity;
import com.learninge.app.data.entity.SyncStateEntity;
import com.learninge.app.data.entity.UserEntity;
import com.learninge.app.data.entity.WordEntity;
import com.learninge.app.data.entity.XpEventEntity;

/**
 * CSDL của app (Room). Đổi lược đồ thì tăng {@link #VERSION} và thêm một bước vào {@link Migrations}; không bao giờ
 * dùng {@code fallbackToDestructiveMigration} vì dữ liệu chưa đồng bộ chỉ có trên máy.
 */
@Database(version = AppDatabase.VERSION, entities = {
        CardProgressEntity.class,
        ContentVersionEntity.class,
        DeckEntity.class,
        ExamAnswerEntity.class,
        ExamAttemptEntity.class,
        ExamQuestionEntity.class,
        ExamTestEntity.class,
        FavoriteEntity.class,
        LanguageEntity.class,
        LeaderboardCacheEntity.class,
        QuizAnswerEntity.class,
        QuizAttemptEntity.class,
        SeedMetaEntity.class,
        SettingsEntity.class,
        StudyLogEntity.class,
        SyncStateEntity.class,
        UserEntity.class,
        WordEntity.class,
        XpEventEntity.class
})
public abstract class AppDatabase extends RoomDatabase {
    public static final String DATABASE_NAME = "learninge.db";
    static final int VERSION = 5;

    private static final Callback CONSTRAINTS = new Callback() {
        @Override
        public void onCreate(@NonNull SupportSQLiteDatabase db) {
            DbConstraints.install(db);
        }
    };

    /**
     * Chưa mở tệp; tệp chỉ mở ở lần truy vấn đầu tiên, trên luồng nền.
     */
    public static AppDatabase create(Context context) {
        return create(context, DATABASE_NAME);
    }

    @VisibleForTesting
    static AppDatabase create(Context context, String name) {
        return Room.databaseBuilder(context.getApplicationContext(), AppDatabase.class, name)
                .addMigrations(Migrations.ALL)
                .addCallback(CONSTRAINTS)
                .build();
    }

    /**
     * Dùng cho test.
     */
    @VisibleForTesting
    public static AppDatabase inMemory(Context context) {
        return Room.inMemoryDatabaseBuilder(context.getApplicationContext(), AppDatabase.class)
                .addCallback(CONSTRAINTS)
                .build();
    }

    public abstract CardProgressDao cardProgressDao();

    public abstract ContentDao contentDao();

    public abstract DeckDao deckDao();

    public abstract ExamDao examDao();

    public abstract FavoriteDao favoriteDao();

    public abstract LanguageDao languageDao();

    public abstract LeaderboardCacheDao leaderboardCacheDao();

    public abstract QuizAttemptDao quizAttemptDao();

    public abstract SettingsDao settingsDao();

    public abstract StatisticsDao statisticsDao();

    public abstract StudyLogDao studyLogDao();

    public abstract SyncOutboxDao syncOutboxDao();

    public abstract SyncStateDao syncStateDao();

    public abstract UserDao userDao();

    public abstract WordDao wordDao();

    public abstract XpDao xpDao();
}
