package com.learninge.app.data.db;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Nâng cấp CSDL thật trên đĩa từ từng phiên bản cũ. Room tự đối chiếu lược đồ khi mở nên thiếu cột, sai khóa hay index
 * là test hỏng.
 */
@RunWith(AndroidJUnit4.class)
public class MigrationTest {
    private static final String NAME = "migration-test.db";
    private static final String[][] VERSIONS = {LegacySchema.V1, LegacySchema.V2, LegacySchema.V3, LegacySchema.V4};

    private Context context;
    private AppDatabase database;

    @Before
    public void clean() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.deleteDatabase(NAME);
    }

    @After
    public void close() {
        if (database != null) {
            database.close();
        }
        context.deleteDatabase(NAME);
    }

    @Test
    public void everyOldVersion_upgradesAndKeepsAllRows() {
        for (int version = 1; version <= VERSIONS.length; version++) {
            clean();
            createOld(version);
            SupportSQLiteDatabase db = open();
            for (String table : new String[]{"users", "user_settings", "sync_state", "languages", "decks", "words",
                    "card_progress", "favorites", "quiz_attempts", "quiz_answers", "exam_tests", "exam_questions",
                    "exam_attempts", "exam_answers", "study_log", "xp_events", "leaderboard_cache", "content_version",
                    "seed_meta"}) {
                assertEquals("v" + version + " " + table, 1, number(db, "SELECT COUNT(*) FROM " + table));
            }
            assertEquals(42, number(db, "SELECT pull_cursor FROM sync_state"));
            assertEquals(1, number(db, "SELECT data_epoch FROM sync_state"));
            assertEquals(3, number(db, "SELECT box FROM card_progress WHERE id = 7 AND word_id = 100"));
            assertEquals(version < 4 ? 0 : 6, number(db, "SELECT lapse_count FROM card_progress"));
            assertEquals(0, number(db, "SELECT retired FROM exam_tests"));
            assertEquals(0, number(db, "SELECT COUNT(*) FROM pragma_foreign_key_check"));
            database.close();
        }
    }

    @Test
    public void upgraded_keepsConstraintsAndCascade() {
        createOld(4);
        SupportSQLiteDatabase db = open();
        // Từ trùng bị chặn, trừ khi bản kia đã xóa.
        assertThrows(SQLiteConstraintException.class, () -> db.execSQL(word(101, 0)));
        db.execSQL(word(102, 1));
        assertThrows(SQLiteConstraintException.class, () -> db.execSQL("UPDATE card_progress SET box = 6"));
        db.execSQL("DELETE FROM users");
        assertEquals(0, number(db, "SELECT COUNT(*) FROM card_progress"));
        assertEquals(0, number(db, "SELECT COUNT(*) FROM quiz_answers"));
    }

    @Test
    public void wordDeletedThenAddedAgain_upgrades() {
        createOld(4);
        try (SQLiteDatabase old = context.openOrCreateDatabase(NAME, Context.MODE_PRIVATE, null)) {
            old.execSQL(word(101, 1));
            old.execSQL(word(102, 1));
        }
        assertEquals(3, number(open(), "SELECT COUNT(*) FROM words"));
    }

    @Test
    public void upgraded_hasSameSchemaAsNewInstall() {
        createOld(4);
        String upgraded = schema(open());
        AppDatabase fresh = AppDatabase.inMemory(context);
        try {
            assertEquals(schema(fresh.getOpenHelper().getWritableDatabase()), upgraded);
        } finally {
            fresh.close();
        }
    }

    private SupportSQLiteDatabase open() {
        database = AppDatabase.create(context, NAME);
        return database.getOpenHelper().getWritableDatabase();
    }

    private void createOld(int version) {
        try (SQLiteDatabase old = context.openOrCreateDatabase(NAME, Context.MODE_PRIVATE, null)) {
            for (int i = 0; i < version; i++) {
                for (String statement : VERSIONS[i]) {
                    old.execSQL(statement);
                }
            }
            old.execSQL("INSERT INTO users (id, server_uuid, email, nickname, display_name, created_at) "
                    + "VALUES (1, 'u-1', 'a@learninge.test', 'minh', 'Minh', 0)");
            old.execSQL("INSERT INTO user_settings (user_id, updated_at) VALUES (1, 0)");
            old.execSQL("INSERT INTO sync_state (user_id, device_id, pull_cursor) VALUES (1, 'device', 42)");
            old.execSQL("INSERT INTO languages VALUES ('en', 'Tiếng Anh', 'en-US', 'Phiên âm (IPA)', 1)");
            old.execSQL("INSERT INTO decks (id, uuid, owner_user_id, name, name_norm, language_code, created_at, "
                    + "updated_at) VALUES (10, 'd-10', 1, 'x', 'x', 'en', 0, 0)");
            old.execSQL(word(100, 0));
            old.execSQL("INSERT INTO card_progress (id, user_id, word_id, box, next_review_date, first_learned_date, "
                    + "last_reviewed_at, updated_at) VALUES (7, 1, 100, 3, '2026-11-12', '2026-11-10', 0, 0)");
            if (version >= 4) {
                old.execSQL("UPDATE card_progress SET lapse_count = 6");
            }
            old.execSQL("INSERT INTO favorites (user_id, word_id, created_at, updated_at) VALUES (1, 100, 0, 0)");
            old.execSQL("INSERT INTO quiz_attempts (id, uuid, user_id, source_type, deck_id, score, correct_count, "
                    + "total_count, duration_sec, created_at, updated_at) "
                    + "VALUES (1, 'q', 1, 'DECK', 10, 1, 1, 1, 1, 0, 0)");
            old.execSQL("INSERT INTO quiz_answers (attempt_id, question_type, word_id, prompt, user_answer, "
                    + "correct_answer) VALUES (1, 'x', 100, 'x', 'x', 'x')");
            old.execSQL("INSERT INTO exam_tests (id, code, exam_tag, title, question_count, duration_sec) "
                    + "VALUES (1, 'E01', 'TOEIC', 'Đề', 1, 60)");
            old.execSQL("INSERT INTO exam_questions (id, test_id, number, question, options_json, correct_index, "
                    + "word_id) VALUES (1, 1, 1, 'x', '[]', 0, 100)");
            old.execSQL("INSERT INTO exam_attempts (id, uuid, user_id, test_id, status, started_at, total_count, "
                    + "updated_at) VALUES (1, 'e', 1, 1, 'IN_PROGRESS', 0, 1, 0)");
            old.execSQL("INSERT INTO exam_answers (attempt_id, question_id, selected_index) VALUES (1, 1, 2)");
            old.execSQL("INSERT INTO study_log (uuid, user_id, activity_type, study_date, created_at, updated_at) "
                    + "VALUES ('s', 1, 'QUIZ', '2026-11-10', 0, 0)");
            old.execSQL("INSERT INTO xp_events (uuid, user_id, source_type, correct_count, wrong_count, total_count, "
                    + "xp_local, occurred_at, local_date, updated_at) VALUES ('x', 1, 'QUIZ', 3, 2, 5, 3, 0, "
                    + "'2026-11-10', 0)");
            old.execSQL("INSERT INTO leaderboard_cache VALUES (1, '2026-11-09', x'01', 0)");
            old.execSQL("INSERT INTO content_version VALUES ('global', 3, 0)");
            old.execSQL("INSERT INTO seed_meta VALUES ('seed_stamp', '1')");
            old.setVersion(version);
        }
    }

    private static String word(int id, int deleted) {
        return "INSERT INTO words (id, uuid, deck_id, term, meaning_vi, search_term, created_at, updated_at, deleted) "
                + "VALUES (" + id + ", 'w-" + id + "', 10, 'apple', 'x', 'apple', 0, 0, " + deleted + ")";
    }

    /**
     * Cột, khóa ngoại, index và trigger của mọi bảng.
     */
    private static String schema(SupportSQLiteDatabase db) {
        String tables = "FROM sqlite_master m JOIN ";
        return rows(db, "SELECT m.name, c.name, c.type, c.\"notnull\", c.dflt_value, c.pk " + tables
                + "pragma_table_info(m.name) c WHERE m.type = 'table' AND m.name NOT LIKE 'sqlite_%' ORDER BY 1, 2")
                + rows(db, "SELECT m.name, f.\"table\", f.\"from\", f.\"to\", f.on_delete " + tables
                + "pragma_foreign_key_list(m.name) f WHERE m.type = 'table' ORDER BY 1, 2, 3")
                + rows(db, "SELECT type, name, REPLACE(sql, '`', '') FROM sqlite_master WHERE type = 'trigger' "
                + "OR name LIKE 'ux_%' ORDER BY 1, 2")
                + rows(db, "SELECT m.name, i.name, i.\"unique\", x.seqno, x.name " + tables
                + "pragma_index_list(m.name) i JOIN pragma_index_info(i.name) x WHERE m.type = 'table' "
                + "ORDER BY 1, 2, 4");
    }

    private static String rows(SupportSQLiteDatabase db, String sql) {
        StringBuilder text = new StringBuilder();
        try (Cursor cursor = db.query(sql)) {
            while (cursor.moveToNext()) {
                for (int i = 0; i < cursor.getColumnCount(); i++) {
                    text.append(cursor.getString(i)).append('|');
                }
                text.append('\n');
            }
        }
        return text.toString();
    }

    private static int number(SupportSQLiteDatabase db, String sql) {
        try (Cursor cursor = db.query(sql)) {
            cursor.moveToFirst();
            return cursor.getInt(0);
        }
    }
}
