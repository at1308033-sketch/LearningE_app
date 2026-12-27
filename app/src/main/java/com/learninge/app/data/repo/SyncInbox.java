package com.learninge.app.data.repo;

import android.database.sqlite.SQLiteConstraintException;

import com.learninge.app.data.dao.ExamDao;
import com.learninge.app.data.db.AppDatabase;
import com.learninge.app.data.entity.CardProgressEntity;
import com.learninge.app.data.entity.DeckEntity;
import com.learninge.app.data.entity.ExamAttemptEntity;
import com.learninge.app.data.entity.ExamTestEntity;
import com.learninge.app.data.entity.FavoriteEntity;
import com.learninge.app.data.entity.QuizAttemptEntity;
import com.learninge.app.data.entity.SettingsEntity;
import com.learninge.app.data.entity.StudyLogEntity;
import com.learninge.app.data.entity.SyncedEntity;
import com.learninge.app.data.entity.WordEntity;
import com.learninge.app.data.entity.XpEventEntity;
import com.learninge.app.data.model.SyncRecord;
import com.learninge.app.data.model.SyncType;
import com.learninge.app.domain.rules.TextNormalizer;

import java.time.Instant;
import java.time.ZoneId;
import java.util.function.LongSupplier;

/**
 * Ghi bản ghi của server vào máy. Nơi gọi mở giao dịch.
 */
public final class SyncInbox {
    // Ngày tính XP theo giờ Việt Nam.
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final AppDatabase database;

    public SyncInbox(AppDatabase database) {
        this.database = database;
    }

    /**
     * @param isForced true với kết quả STALE: server đã phân xử nên ghi đè kể cả khi bản trên máy còn chờ đẩy
     * @return false nếu thiếu bản ghi cha (bộ, từ, đề), cần thử lại sau khi trang khác được ghi
     */
    public boolean apply(long userId, SyncRecord record, boolean isForced) {
        return switch (record.type()) {
            case SETTINGS -> applySettings(userId, record, isForced);
            case DECK -> applyDeck(userId, record, isForced);
            case WORD -> applyWord(record, isForced);
            case CARD_PROGRESS -> applyCard(userId, record, isForced);
            case FAVORITE -> applyFavorite(userId, record, isForced);
            case STUDY_LOG -> applyStudyLog(userId, record);
            case QUIZ_ATTEMPT -> applyQuiz(userId, record);
            case EXAM_ATTEMPT -> applyExam(userId, record);
            case XP_EVENT -> applyXp(userId, record);
        };
    }

    private boolean applySettings(long userId, SyncRecord record, boolean isForced) {
        SettingsEntity local = database.settingsDao().findRow(userId);
        boolean isLocalNewer = local != null && local.dirty && local.updatedAt > record.updatedAt();
        if (isForced || !isLocalNewer) {
            database.settingsDao().applyRemote(userId, record.text("level"), (int) record.number("daily_goal"),
                    record.updatedAt());
        }
        return true;
    }

    private boolean applyDeck(long userId, SyncRecord record, boolean isForced) {
        DeckEntity found = database.deckDao().findByUuid(record.key());
        if (!isForced && isLocalNewer(found, record)) {
            return true;
        }
        String name = record.isDeleted() ? record.text("name") : freeDeckName(userId, record);
        DeckEntity deck = found != null ? found : new DeckEntity();
        deck.uuid = record.key();
        putSync(deck, record);
        // Hai máy tạo hai bộ trùng tên thì giữ cả hai, bộ kéo về sau được đổi tên và đẩy lại.
        deck.dirty = !name.equals(record.text("name"));
        deck.ownerUserId = userId;
        deck.name = name;
        deck.nameNorm = TextNormalizer.normalize(name);
        deck.description = record.text("description");
        deck.languageCode = record.text("language_code");
        deck.icon = record.text("icon");
        deck.isDefault = record.number("is_default") == 1;
        deck.sortOrder = (int) record.number("sort_order");
        deck.createdAt = record.number("created_at");
        deck.deleted = record.isDeleted();
        if (found == null) {
            database.deckDao().insert(deck);
        } else {
            database.deckDao().update(deck);
        }
        return true;
    }

    private String freeDeckName(long userId, SyncRecord record) {
        String base = record.text("name");
        String name = base;
        int n = 2;
        while (database.deckDao().existsNameExcept(userId, TextNormalizer.normalize(name), record.key())) {
            name = base + " (" + n++ + ")";
        }
        return name;
    }

    private boolean applyWord(SyncRecord record, boolean isForced) {
        DeckEntity deck = database.deckDao().findByUuid(record.text("deck_uuid"));
        if (deck == null) {
            return false;
        }
        WordEntity found = database.wordDao().findByUuid(record.key());
        if (!isForced && isLocalNewer(found, record)) {
            return true;
        }
        String searchTerm = TextNormalizer.searchKey(record.text("term"), deck.languageCode);
        boolean isLoser = !record.isDeleted() && !winsDuplicate(deck.id, searchTerm, record);
        WordEntity word = found != null ? found : new WordEntity();
        word.uuid = record.key();
        putSync(word, record);
        word.dirty = isLoser;
        word.deckId = deck.id;
        word.term = record.text("term");
        word.reading = record.text("reading");
        word.partOfSpeech = record.text("part_of_speech");
        word.meaningVi = record.text("meaning_vi");
        word.example = record.text("example");
        word.exampleTranslation = record.text("example_translation");
        word.searchTerm = searchTerm;
        word.searchReading = record.has("reading") ? TextNormalizer.stripMarks(record.text("reading")) : null;
        word.searchMeaning = TextNormalizer.stripMarks(record.text("meaning_vi"));
        word.sortOrder = (int) record.number("sort_order");
        word.createdAt = record.number("created_at");
        word.deleted = record.isDeleted() || isLoser;
        if (found == null) {
            database.wordDao().insert(word);
        } else {
            database.wordDao().update(word);
        }
        return true;
    }

    /**
     * Hai máy thêm cùng một từ vào cùng bộ thì giữ bản sửa sau, bản kia thành tombstone và được đẩy lại.
     */
    private boolean winsDuplicate(long deckId, String searchTerm, SyncRecord record) {
        WordEntity other = database.wordDao().findDuplicate(deckId, searchTerm, record.key());
        if (other == null) {
            return true;
        }
        if (other.updatedAt > record.updatedAt()) {
            return false;
        }
        database.wordDao().markDeleted(other.id, record.updatedAt());
        return true;
    }

    private boolean applyCard(long userId, SyncRecord record, boolean isForced) {
        WordEntity word = database.wordDao().findByUuid(record.key());
        if (word == null) {
            return false;
        }
        CardProgressEntity found = database.cardProgressDao().find(userId, word.id);
        if (!isForced && isLocalNewer(found, record)) {
            return true;
        }
        CardProgressEntity card = found != null ? found : new CardProgressEntity();
        card.userId = userId;
        card.wordId = word.id;
        card.box = (int) record.number("box");
        card.nextReviewDate = record.text("next_review_date");
        card.firstLearnedDate = record.text("first_learned_date");
        card.lastReviewedAt = record.number("last_reviewed_at");
        card.reviewCount = (int) record.number("review_count");
        card.lapseCount = (int) record.number("lapse_count");
        putSync(card, record);
        if (found == null) {
            database.cardProgressDao().insert(card);
        } else {
            database.cardProgressDao().update(card);
        }
        return true;
    }

    private boolean applyFavorite(long userId, SyncRecord record, boolean isForced) {
        WordEntity word = database.wordDao().findByUuid(record.key());
        if (word == null) {
            return false;
        }
        FavoriteEntity found = database.favoriteDao().find(userId, word.id);
        if (!isForced && isLocalNewer(found, record)) {
            return true;
        }
        FavoriteEntity favorite = found != null ? found : new FavoriteEntity();
        favorite.userId = userId;
        favorite.wordId = word.id;
        favorite.createdAt = record.number("created_at");
        favorite.deleted = record.isDeleted();
        putSync(favorite, record);
        if (found == null) {
            database.favoriteDao().insert(favorite);
        } else {
            database.favoriteDao().update(favorite);
        }
        return true;
    }

    // Bốn loại dưới chỉ thêm: đã có uuid thì giữ bản trên máy, và khỏi đẩy vì máy chủ đã có.

    private boolean applyStudyLog(long userId, SyncRecord record) {
        StudyLogEntity log = new StudyLogEntity();
        log.uuid = record.key();
        putSync(log, record);
        log.userId = userId;
        log.activityType = record.text("activity_type");
        log.refUuid = record.text("ref_uuid");
        log.studyDate = record.text("study_date");
        log.createdAt = record.number("created_at");
        if (!isInserted(() -> database.studyLogDao().insertIfAbsent(log))) {
            database.syncOutboxDao().markKnownStudyLog(record.key(), record.serverSeq());
        }
        return true;
    }

    private boolean applyQuiz(long userId, SyncRecord record) {
        DeckEntity deck = record.has("deck_ref") ? database.deckDao().findByUuid(record.text("deck_ref")) : null;
        QuizAttemptEntity attempt = new QuizAttemptEntity();
        attempt.uuid = record.key();
        putSync(attempt, record);
        attempt.userId = userId;
        attempt.sourceType = record.text("source_type");
        attempt.deckId = deck == null ? null : deck.id;
        attempt.score = (int) record.number("score");
        attempt.correctCount = (int) record.number("correct_count");
        attempt.totalCount = (int) record.number("total_count");
        attempt.durationSec = (int) record.number("duration_sec");
        attempt.createdAt = record.number("created_at");
        if (!isInserted(() -> database.quizAttemptDao().insertIfAbsent(attempt))) {
            database.syncOutboxDao().markKnownQuizAttempt(record.key(), record.serverSeq());
        }
        return true;
    }

    private boolean applyExam(long userId, SyncRecord record) {
        ExamTestEntity test = database.examDao().findTestRow(record.text("test_code"));
        if (test == null) {
            return false;
        }
        ExamAttemptEntity attempt = new ExamAttemptEntity();
        attempt.uuid = record.key();
        attempt.updatedAt = record.updatedAt();
        attempt.serverSeq = record.serverSeq();
        attempt.userId = userId;
        attempt.testId = test.id;
        attempt.status = ExamDao.SUBMITTED;
        attempt.score = (int) record.number("score");
        attempt.correctCount = (int) record.number("correct_count");
        attempt.totalCount = (int) record.number("total_count");
        attempt.durationSec = (int) record.number("duration_sec");
        attempt.startedAt = record.number("started_at");
        attempt.submittedAt = record.number("submitted_at");
        if (!isInserted(() -> database.examDao().insertIfAbsent(attempt))) {
            database.syncOutboxDao().markKnownExamAttempt(record.key(), record.serverSeq());
        }
        return true;
    }

    private boolean applyXp(long userId, SyncRecord record) {
        XpEventEntity event = new XpEventEntity();
        event.uuid = record.key();
        putSync(event, record);
        event.userId = userId;
        event.sourceType = record.text("source_type");
        event.refUuid = record.text("ref_uuid");
        event.correctCount = (int) record.number("correct_count");
        event.wrongCount = (int) record.number("wrong_count");
        event.totalCount = (int) record.number("total_count");
        event.xpLocal = (int) record.number("xp_awarded");
        event.occurredAt = record.number("occurred_at");
        event.localDate = Instant.ofEpochMilli(event.occurredAt).atZone(VIETNAM).toLocalDate().toString();
        if (!isInserted(() -> database.xpDao().insertIfAbsent(event))) {
            database.syncOutboxDao().markKnownXpEvent(record.key(), record.serverSeq());
        }
        if (record.has("xp_awarded")) {
            // Số XP server tính thay cho ước tính trên máy.
            database.xpDao().saveAwarded(record.key(), (int) record.number("xp_awarded"));
        }
        return true;
    }

    /**
     * false nếu đã có uuid, hoặc bản ghi không hợp lệ với phiên bản app này (vd loại hoạt động mới): bỏ qua riêng bản
     * đó thay vì làm hỏng cả lượt đồng bộ.
     */
    private static boolean isInserted(LongSupplier insert) {
        try {
            return insert.getAsLong() != -1;
        } catch (SQLiteConstraintException invalid) {
            return false;
        }
    }

    private static boolean isLocalNewer(SyncedEntity local, SyncRecord record) {
        return local != null && local.dirty && local.updatedAt > record.updatedAt();
    }

    private static void putSync(SyncedEntity row, SyncRecord record) {
        row.updatedAt = record.updatedAt();
        row.dirty = false;
        row.serverSeq = record.serverSeq();
    }
}
