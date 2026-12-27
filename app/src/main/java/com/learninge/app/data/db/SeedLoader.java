package com.learninge.app.data.db;

import android.content.Context;
import android.content.res.AssetManager;
import android.database.SQLException;

import com.learninge.app.core.ErrorCode;
import com.learninge.app.core.Result;
import com.learninge.app.data.entity.SeedMetaEntity;
import com.learninge.app.data.io.SeedContent.SeedDeck;
import com.learninge.app.data.io.SeedContent.SeedExam;
import com.learninge.app.data.io.SeedContent.SeedLanguage;
import com.learninge.app.data.io.SeedParser;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Nạp nội dung có sẵn từ {@code assets/seed} vào CSDL trong một giao dịch. Chạy lại bao nhiêu lần cũng được: chỉ mục có
 * {@code version} lớn hơn bản đã cài mới được ghi, và từ được sửa tại chỗ theo {@code uid} nên tiến độ học không mất.
 */
public final class SeedLoader {
    private static final String ROOT = "seed";
    private static final String META_STAMP = "seed_stamp";

    private final AssetManager assets;
    private final AppDatabase database;
    private final ContentWriter writer;

    public SeedLoader(Context context, AppDatabase database, Clock clock) {
        this(context.getAssets(), database, clock);
    }

    SeedLoader(AssetManager assets, AppDatabase database, Clock clock) {
        this.assets = assets;
        this.database = database;
        writer = new ContentWriter(database, clock);
    }

    /**
     * @param stamp đổi mỗi khi APK được cài lại; giống lần trước thì không cần đọc file.
     */
    public Result<Void> loadIfNeeded(String stamp) {
        if (stamp.equals(database.contentDao().findMeta(META_STAMP))) {
            return Result.ok(null);
        }
        try {
            // Đọc hết tệp trước, giao dịch chỉ gồm phần ghi.
            Content content = readAll();
            database.runInTransaction(() -> {
                write(content);
                putMeta(META_STAMP, stamp);
            });
            return Result.ok(null);
        } catch (JSONException | IOException broken) {
            return Result.error(ErrorCode.FILE_FORMAT, broken.getMessage());
        } catch (SQLException failed) {
            return Result.error(ErrorCode.DB, failed.getMessage());
        }
    }

    private record Content(List<SeedLanguage> languages, List<SeedDeck> decks, List<SeedExam> exams) {
    }

    private Content readAll() throws JSONException, IOException {
        List<SeedDeck> decks = new ArrayList<>();
        String[] files = assets.list(ROOT + "/decks");
        for (String file : files == null ? new String[0] : files) {
            decks.add(SeedParser.deck(read(ROOT + "/decks/" + file)));
        }
        boolean hasExams = List.of(assets.list(ROOT)).contains("exams.json");
        return new Content(SeedParser.languages(read(ROOT + "/languages.json")), decks,
                hasExams ? SeedParser.exams(read(ROOT + "/exams.json")) : List.of());
    }

    private void write(Content content) {
        content.languages().forEach(writer::putLanguage);
        for (SeedDeck deck : content.decks()) {
            if (writer.isNewer("deck:" + deck.code(), deck.version())) {
                writer.putDeck(deck);
            }
        }
        for (SeedExam exam : content.exams()) {
            if (writer.isNewer("exam:" + exam.code(), exam.version())) {
                writer.putExam(exam);
            }
        }
    }

    private void putMeta(String key, String value) {
        SeedMetaEntity meta = new SeedMetaEntity();
        meta.key = key;
        meta.value = value;
        database.contentDao().saveMeta(meta);
    }

    private String read(String path) throws IOException {
        try (InputStream in = assets.open(path); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            for (int n = in.read(buffer); n > 0; n = in.read(buffer)) {
                out.write(buffer, 0, n);
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }
}
