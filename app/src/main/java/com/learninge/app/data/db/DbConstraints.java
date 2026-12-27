package com.learninge.app.data.db;

import androidx.sqlite.db.SupportSQLiteDatabase;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Ràng buộc mà annotation của Room không khai báo được: index duy nhất chỉ tính dòng chưa xóa, và điều kiện CHECK (viết
 * thành trigger). Cài khi tạo CSDL và sau migration dựng lại bảng.
 */
final class DbConstraints {
    /**
     * Bảng → điều kiện mỗi dòng phải thỏa; sai thì câu ghi bị hủy như vi phạm CHECK. {@code NEW.cột} null thì bỏ qua.
     */
    private static final Map<String, String> CHECKS = new LinkedHashMap<>();

    static {
        CHECKS.put("user_settings", "NEW.level IN ('A1','A2','B1') AND NEW.daily_goal IN (5,10,15,20) "
                + "AND NEW.reminder_minute BETWEEN 0 AND 1439 AND NEW.current_streak >= 0 AND NEW.longest_streak >= 0");
        CHECKS.put("sync_state", "NEW.pull_cursor >= 0");
        // Bộ có sẵn chỉ đọc nên không bao giờ chờ đẩy.
        CHECKS.put("decks", "(NEW.level IS NULL OR NEW.level IN ('A1','A2','B1')) "
                + "AND (NEW.owner_user_id IS NOT NULL OR NEW.dirty = 0)");
        CHECKS.put("card_progress", "NEW.box BETWEEN 1 AND 5 AND NEW.review_count >= 0 AND NEW.lapse_count >= 0");
        CHECKS.put("quiz_attempts", "NEW.source_type IN ('DECK') AND NEW.score BETWEEN 0 AND 100 "
                + "AND NEW.total_count > 0");
        CHECKS.put("exam_tests", "NEW.question_count > 0 AND NEW.duration_sec > 0");
        CHECKS.put("exam_questions", "NEW.correct_index BETWEEN 0 AND 3");
        // Chỉ lượt đã nộp mới được đẩy lên server.
        CHECKS.put("exam_attempts", "NEW.status IN ('IN_PROGRESS','SUBMITTED') "
                + "AND (NEW.score IS NULL OR NEW.score BETWEEN 0 AND 100) "
                + "AND (NEW.dirty = 0 OR NEW.status = 'SUBMITTED')");
        CHECKS.put("exam_answers", "NEW.selected_index BETWEEN 0 AND 3");
        CHECKS.put("study_log", "NEW.activity_type IN ('LEARN','REVIEW','QUIZ','EXAM')");
        CHECKS.put("xp_events", "NEW.source_type IN ('CARD_SESSION','QUIZ','EXAM') AND NEW.correct_count >= 0 "
                + "AND NEW.wrong_count >= 0 AND NEW.total_count = NEW.correct_count + NEW.wrong_count");
    }

    private DbConstraints() {
    }

    static void install(SupportSQLiteDatabase db) {
        // Room tạo hai index này không có WHERE; giữ nguyên tên và cột nên vẫn khớp khi Room đối chiếu lược đồ.
        db.execSQL("DROP INDEX IF EXISTS ux_decks_owner_name");
        db.execSQL("CREATE UNIQUE INDEX ux_decks_owner_name ON decks(owner_user_id, name_norm) "
                + "WHERE deleted = 0 AND owner_user_id IS NOT NULL");
        db.execSQL("DROP INDEX IF EXISTS ux_words_deck_term");
        db.execSQL("CREATE UNIQUE INDEX ux_words_deck_term ON words(deck_id, search_term) WHERE deleted = 0");
        CHECKS.forEach((table, condition) -> {
            for (String event : new String[]{"INSERT", "UPDATE"}) {
                String name = "ck_" + table + "_" + event.toLowerCase(Locale.ROOT);
                db.execSQL("DROP TRIGGER IF EXISTS " + name);
                db.execSQL("CREATE TRIGGER " + name + " BEFORE " + event + " ON " + table + " WHEN NOT (" + condition
                        + ") BEGIN SELECT RAISE(ABORT, 'CHECK constraint failed: " + table + "'); END");
            }
        });
    }
}
