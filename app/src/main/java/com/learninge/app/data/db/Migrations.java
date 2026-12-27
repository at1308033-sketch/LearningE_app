package com.learninge.app.data.db;

import androidx.annotation.NonNull;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

/**
 * Các bước nâng cấp CSDL, giữ nguyên dữ liệu người dùng. Câu SQL ở đây là ảnh chụp lược đồ của đúng phiên bản đó: không
 * sửa khi entity đổi, chỉ thêm bước mới.
 */
final class Migrations {

    private static final Migration V1_TO_V2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE exam_tests ADD COLUMN retired INTEGER NOT NULL DEFAULT 0 CHECK (retired IN (0,1))");
        }
    };

    /**
     * Kỷ nguyên 1 = kho máy chủ chưa từng được khôi phục.
     */
    private static final Migration V2_TO_V3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE sync_state ADD COLUMN data_epoch INTEGER NOT NULL DEFAULT 1");
        }
    };

    /**
     * Đếm số lần quên của thẻ, để phiên ôn đưa từ hay quên lên trước ({@code ReviewPriority}).
     */
    private static final Migration V3_TO_V4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE card_progress ADD COLUMN lapse_count INTEGER NOT NULL DEFAULT 0 "
                    + "CHECK (lapse_count >= 0)");
        }
    };

    /**
     * Từ {@code SQLiteOpenHelper} sang Room: dữ liệu giữ nguyên, dựng lại bảng vì Room đòi khóa chính NOT NULL và index
     * duy nhất có tên thay cho UNIQUE trong câu tạo bảng. Hai index {@code ux_*} do {@link DbConstraints} tạo vì chỉ
     * tính dòng chưa xóa.
     */
    private static final Migration V4_TO_V5 = new Migration(4, 5) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            rebuildAll(db);
            DbConstraints.install(db);
        }
    };

    static final Migration[] ALL = {V1_TO_V2, V2_TO_V3, V3_TO_V4, V4_TO_V5};

    private Migrations() {
    }

    private static void rebuildAll(SupportSQLiteDatabase db) {
        rebuild(db, "users",
                "id, server_uuid, email, nickname, display_name, onboarded, created_at",
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, server_uuid TEXT NOT NULL, email TEXT NOT NULL, "
                        + "nickname TEXT NOT NULL, display_name TEXT NOT NULL, onboarded INTEGER NOT NULL DEFAULT 0, "
                        + "created_at INTEGER NOT NULL",
                "CREATE UNIQUE INDEX index_users_server_uuid ON users(server_uuid)",
                "CREATE UNIQUE INDEX index_users_email ON users(email)");
        rebuild(db, "user_settings",
                "user_id, level, daily_goal, reminder_enabled, reminder_minute, current_streak, longest_streak, "
                        + "last_study_date, updated_at, dirty",
                "user_id INTEGER NOT NULL, level TEXT NOT NULL DEFAULT 'A1', "
                        + "daily_goal INTEGER NOT NULL DEFAULT 10, reminder_enabled INTEGER NOT NULL DEFAULT 1, "
                        + "reminder_minute INTEGER NOT NULL DEFAULT 1200, current_streak INTEGER NOT NULL DEFAULT 0, "
                        + "longest_streak INTEGER NOT NULL DEFAULT 0, last_study_date TEXT, "
                        + "updated_at INTEGER NOT NULL, dirty INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(user_id), "
                        + "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE");
        rebuild(db, "sync_state",
                "user_id, device_id, pull_cursor, last_sync_at, last_attempt_at, last_error_code, "
                        + "last_error_at, data_epoch",
                "user_id INTEGER NOT NULL, device_id TEXT NOT NULL, pull_cursor INTEGER NOT NULL DEFAULT 0, "
                        + "last_sync_at INTEGER, last_attempt_at INTEGER, last_error_code TEXT, last_error_at INTEGER, "
                        + "data_epoch INTEGER NOT NULL DEFAULT 1, PRIMARY KEY(user_id), "
                        + "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE");
        rebuild(db, "languages",
                "code, name_vi, tts_locale, reading_label, sort_order",
                "code TEXT NOT NULL, name_vi TEXT NOT NULL, tts_locale TEXT NOT NULL, "
                        + "reading_label TEXT NOT NULL, sort_order INTEGER NOT NULL, PRIMARY KEY(code)");
        rebuild(db, "decks",
                "id, uuid, code, owner_user_id, name, name_norm, description, language_code, level, icon, "
                        + "exam_tag, is_default, sort_order, created_at, deleted, updated_at, dirty, server_seq",
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, uuid TEXT NOT NULL, code TEXT, "
                        + "owner_user_id INTEGER, name TEXT NOT NULL, name_norm TEXT NOT NULL, description TEXT, "
                        + "language_code TEXT NOT NULL, level TEXT, icon TEXT, exam_tag TEXT, "
                        + "is_default INTEGER NOT NULL DEFAULT 0, sort_order INTEGER NOT NULL DEFAULT 0, "
                        + "created_at INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0, "
                        + "updated_at INTEGER NOT NULL, dirty INTEGER NOT NULL DEFAULT 1, server_seq INTEGER, "
                        + "FOREIGN KEY(owner_user_id) REFERENCES users(id) ON DELETE CASCADE, "
                        + "FOREIGN KEY(language_code) REFERENCES languages(code)",
                "CREATE UNIQUE INDEX index_decks_uuid ON decks(uuid)",
                "CREATE UNIQUE INDEX index_decks_code ON decks(code)",
                "CREATE INDEX index_decks_language_code ON decks(language_code)",
                "CREATE INDEX idx_decks_owner ON decks(owner_user_id, sort_order)",
                "CREATE INDEX idx_decks_dirty ON decks(dirty)");
        rebuild(db, "words",
                "id, uuid, deck_id, term, reading, part_of_speech, meaning_vi, example, example_translation, "
                        + "search_term, search_reading, search_meaning, sort_order, created_at, deleted, updated_at, "
                        + "dirty, server_seq",
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, uuid TEXT NOT NULL, deck_id INTEGER NOT NULL, "
                        + "term TEXT NOT NULL, reading TEXT, part_of_speech TEXT, meaning_vi TEXT NOT NULL, "
                        + "example TEXT, "
                        + "example_translation TEXT, search_term TEXT NOT NULL, search_reading TEXT, "
                        + "search_meaning TEXT, sort_order INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL, "
                        + "deleted INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL, "
                        + "dirty INTEGER NOT NULL DEFAULT 1, server_seq INTEGER, "
                        + "FOREIGN KEY(deck_id) REFERENCES decks(id) ON DELETE CASCADE",
                "CREATE UNIQUE INDEX index_words_uuid ON words(uuid)",
                "CREATE INDEX idx_words_deck ON words(deck_id, sort_order)",
                "CREATE INDEX idx_words_search ON words(search_term)",
                "CREATE INDEX idx_words_dirty ON words(dirty)");
        rebuild(db, "card_progress",
                "id, user_id, word_id, box, next_review_date, first_learned_date, last_reviewed_at, "
                        + "review_count, lapse_count, updated_at, dirty, server_seq",
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, user_id INTEGER NOT NULL, "
                        + "word_id INTEGER NOT NULL, box INTEGER NOT NULL, next_review_date TEXT NOT NULL, "
                        + "first_learned_date TEXT NOT NULL, last_reviewed_at INTEGER NOT NULL, "
                        + "review_count INTEGER NOT NULL DEFAULT 0, lapse_count INTEGER NOT NULL DEFAULT 0, "
                        + "updated_at INTEGER NOT NULL, dirty INTEGER NOT NULL DEFAULT 1, server_seq INTEGER, "
                        + "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE, "
                        + "FOREIGN KEY(word_id) REFERENCES words(id) ON DELETE CASCADE",
                "CREATE UNIQUE INDEX index_card_progress_user_id_word_id ON card_progress(user_id, word_id)",
                "CREATE INDEX index_card_progress_word_id ON card_progress(word_id)",
                "CREATE INDEX idx_progress_due ON card_progress(user_id, next_review_date)",
                "CREATE INDEX idx_progress_dirty ON card_progress(dirty)");
        rebuild(db, "favorites",
                "user_id, word_id, created_at, deleted, updated_at, dirty, server_seq",
                "user_id INTEGER NOT NULL, word_id INTEGER NOT NULL, created_at INTEGER NOT NULL, "
                        + "deleted INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL, "
                        + "dirty INTEGER NOT NULL DEFAULT 1, server_seq INTEGER, PRIMARY KEY(user_id, word_id), "
                        + "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE, "
                        + "FOREIGN KEY(word_id) REFERENCES words(id) ON DELETE CASCADE",
                "CREATE INDEX index_favorites_word_id ON favorites(word_id)",
                "CREATE INDEX idx_favorites_dirty ON favorites(dirty)");
        rebuild(db, "quiz_attempts",
                "id, uuid, user_id, source_type, deck_id, score, correct_count, total_count, duration_sec, "
                        + "created_at, updated_at, dirty, server_seq",
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, uuid TEXT NOT NULL, user_id INTEGER NOT NULL, "
                        + "source_type TEXT NOT NULL, deck_id INTEGER, score INTEGER NOT NULL, "
                        + "correct_count INTEGER NOT NULL, total_count INTEGER NOT NULL, "
                        + "duration_sec INTEGER NOT NULL, "
                        + "created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, dirty INTEGER NOT NULL DEFAULT 1, "
                        + "server_seq INTEGER, FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE, "
                        + "FOREIGN KEY(deck_id) REFERENCES decks(id) ON DELETE SET NULL",
                "CREATE UNIQUE INDEX index_quiz_attempts_uuid ON quiz_attempts(uuid)",
                "CREATE INDEX index_quiz_attempts_deck_id ON quiz_attempts(deck_id)",
                "CREATE INDEX idx_attempts_user_time ON quiz_attempts(user_id, created_at)",
                "CREATE INDEX idx_quiz_attempts_dirty ON quiz_attempts(dirty)");
        rebuild(db, "quiz_answers",
                "id, attempt_id, question_type, word_id, prompt, user_answer, correct_answer, is_correct",
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, attempt_id INTEGER NOT NULL, "
                        + "question_type TEXT NOT NULL, word_id INTEGER, prompt TEXT NOT NULL, "
                        + "user_answer TEXT NOT NULL, "
                        + "correct_answer TEXT NOT NULL, is_correct INTEGER NOT NULL DEFAULT 0, "
                        + "FOREIGN KEY(attempt_id) REFERENCES quiz_attempts(id) ON DELETE CASCADE, "
                        + "FOREIGN KEY(word_id) REFERENCES words(id) ON DELETE SET NULL",
                "CREATE INDEX idx_quiz_answers_attempt ON quiz_answers(attempt_id)",
                "CREATE INDEX index_quiz_answers_word_id ON quiz_answers(word_id)");
        rebuild(db, "exam_tests",
                "id, code, exam_tag, title, part_label, question_count, duration_sec, description, sort_order, "
                        + "retired",
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, code TEXT NOT NULL, exam_tag TEXT NOT NULL, "
                        + "title TEXT NOT NULL, part_label TEXT, question_count INTEGER NOT NULL, "
                        + "duration_sec INTEGER NOT NULL, description TEXT, sort_order INTEGER NOT NULL DEFAULT 0, "
                        + "retired INTEGER NOT NULL DEFAULT 0",
                "CREATE UNIQUE INDEX index_exam_tests_code ON exam_tests(code)");
        rebuild(db, "exam_questions",
                "id, test_id, number, passage, question, options_json, correct_index, explanation, word_id",
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, test_id INTEGER NOT NULL, "
                        + "number INTEGER NOT NULL, passage TEXT, question TEXT NOT NULL, options_json TEXT NOT NULL, "
                        + "correct_index INTEGER NOT NULL, explanation TEXT, word_id INTEGER, "
                        + "FOREIGN KEY(test_id) REFERENCES exam_tests(id) ON DELETE CASCADE, "
                        + "FOREIGN KEY(word_id) REFERENCES words(id) ON DELETE SET NULL",
                "CREATE UNIQUE INDEX index_exam_questions_test_id_number ON exam_questions(test_id, number)",
                "CREATE INDEX index_exam_questions_word_id ON exam_questions(word_id)");
        rebuild(db, "exam_attempts",
                "id, uuid, user_id, test_id, status, started_at, submitted_at, score, correct_count, "
                        + "total_count, duration_sec, updated_at, dirty, server_seq",
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, uuid TEXT NOT NULL, user_id INTEGER NOT NULL, "
                        + "test_id INTEGER NOT NULL, status TEXT NOT NULL, started_at INTEGER NOT NULL, "
                        + "submitted_at INTEGER, score INTEGER, correct_count INTEGER, total_count INTEGER NOT NULL, "
                        + "duration_sec INTEGER, updated_at INTEGER NOT NULL, dirty INTEGER NOT NULL DEFAULT 0, "
                        + "server_seq INTEGER, FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE, "
                        + "FOREIGN KEY(test_id) REFERENCES exam_tests(id) ON DELETE CASCADE",
                "CREATE UNIQUE INDEX index_exam_attempts_uuid ON exam_attempts(uuid)",
                "CREATE INDEX index_exam_attempts_test_id ON exam_attempts(test_id)",
                "CREATE INDEX idx_exam_attempts_user ON exam_attempts(user_id, test_id, status)",
                "CREATE INDEX idx_exam_attempts_dirty ON exam_attempts(dirty)");
        rebuild(db, "exam_answers",
                "attempt_id, question_id, selected_index, flagged",
                "attempt_id INTEGER NOT NULL, question_id INTEGER NOT NULL, selected_index INTEGER, "
                        + "flagged INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(attempt_id, question_id), "
                        + "FOREIGN KEY(attempt_id) REFERENCES exam_attempts(id) ON DELETE CASCADE, "
                        + "FOREIGN KEY(question_id) REFERENCES exam_questions(id) ON DELETE CASCADE",
                "CREATE INDEX index_exam_answers_question_id ON exam_answers(question_id)");
        rebuild(db, "study_log",
                "id, uuid, user_id, activity_type, ref_uuid, study_date, created_at, updated_at, dirty, "
                        + "server_seq",
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, uuid TEXT NOT NULL, user_id INTEGER NOT NULL, "
                        + "activity_type TEXT NOT NULL, ref_uuid TEXT, study_date TEXT NOT NULL, "
                        + "created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, dirty INTEGER NOT NULL DEFAULT 1, "
                        + "server_seq INTEGER, FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE",
                "CREATE UNIQUE INDEX index_study_log_uuid ON study_log(uuid)",
                "CREATE INDEX idx_log_user_date ON study_log(user_id, study_date)",
                "CREATE INDEX idx_study_log_dirty ON study_log(dirty)");
        rebuild(db, "xp_events",
                "id, uuid, user_id, source_type, ref_uuid, correct_count, wrong_count, total_count, xp_local, "
                        + "xp_awarded, occurred_at, local_date, updated_at, dirty, server_seq",
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, uuid TEXT NOT NULL, user_id INTEGER NOT NULL, "
                        + "source_type TEXT NOT NULL, ref_uuid TEXT, correct_count INTEGER NOT NULL, "
                        + "wrong_count INTEGER NOT NULL, total_count INTEGER NOT NULL, xp_local INTEGER NOT NULL, "
                        + "xp_awarded INTEGER, occurred_at INTEGER NOT NULL, local_date TEXT NOT NULL, "
                        + "updated_at INTEGER NOT NULL, dirty INTEGER NOT NULL DEFAULT 1, server_seq INTEGER, "
                        + "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE",
                "CREATE UNIQUE INDEX index_xp_events_uuid ON xp_events(uuid)",
                "CREATE INDEX idx_xp_user_date ON xp_events(user_id, local_date)",
                "CREATE INDEX idx_xp_events_dirty ON xp_events(dirty)");
        rebuild(db, "leaderboard_cache",
                "user_id, week_start, payload, fetched_at",
                "user_id INTEGER NOT NULL, week_start TEXT NOT NULL, payload BLOB NOT NULL, "
                        + "fetched_at INTEGER NOT NULL, PRIMARY KEY(user_id, week_start), "
                        + "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE");
        rebuild(db, "content_version",
                "item_key, version, installed_at",
                "item_key TEXT NOT NULL, version INTEGER NOT NULL, installed_at INTEGER NOT NULL, "
                        + "PRIMARY KEY(item_key)");
        rebuild(db, "seed_meta",
                "key, value",
                "key TEXT NOT NULL, value TEXT NOT NULL, PRIMARY KEY(key)");
    }

    /**
     * Tạo bảng mới, chép dữ liệu, bỏ bảng cũ rồi đổi tên (cách SQLite khuyên dùng). Room chỉ bật khóa ngoại sau khi
     * nâng cấp xong nên bỏ bảng cha không xóa liên đới bảng con.
     */
    private static void rebuild(SupportSQLiteDatabase db, String table, String columns, String definition,
                                String... indices) {
        db.execSQL("CREATE TABLE new_" + table + " (" + definition + ")");
        db.execSQL("INSERT INTO new_" + table + " (" + columns + ") SELECT " + columns + " FROM " + table);
        db.execSQL("DROP TABLE " + table);
        db.execSQL("ALTER TABLE new_" + table + " RENAME TO " + table);
        for (String index : indices) {
            db.execSQL(index);
        }
    }
}
