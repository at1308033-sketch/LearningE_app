package com.learninge.app.data.repo;

import com.learninge.app.data.db.AppDatabase;
import com.learninge.app.data.db.ContentWriter;
import com.learninge.app.data.io.SeedContent.SeedDeck;
import com.learninge.app.data.io.SeedContent.SeedExam;
import com.learninge.app.data.io.SeedContent.SeedLanguage;

import java.time.Clock;
import java.util.List;

/**
 * Phiên bản nội dung đã cài và việc ghi nội dung mới trong một giao dịch.
 */
public final class ContentRepository {
    private static final String GLOBAL = "global";

    private final AppDatabase database;
    private final Clock clock;

    public ContentRepository(AppDatabase database, Clock clock) {
        this.database = database;
        this.clock = clock;
    }

    public long installedVersion() {
        Long version = database.contentDao().findVersion(GLOBAL);
        return version == null ? 0 : version;
    }

    public boolean isNewer(String key, int version) {
        return new ContentWriter(database, clock).isNewer(key, version);
    }

    /**
     * Tất cả hoặc không gì cả: lỗi giữa chừng thì giữ nguyên nội dung cũ.
     */
    public void install(long version, List<SeedLanguage> languages, List<SeedDeck> decks, List<SeedExam> exams) {
        database.runInTransaction(() -> {
            ContentWriter writer = new ContentWriter(database, clock);
            languages.forEach(writer::putLanguage);
            decks.forEach(writer::putDeck);
            exams.forEach(writer::putExam);
            writer.installed(GLOBAL, version);
        });
    }
}
