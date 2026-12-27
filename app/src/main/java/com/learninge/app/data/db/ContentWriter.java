package com.learninge.app.data.db;

import com.learninge.app.data.entity.ContentVersionEntity;
import com.learninge.app.data.entity.DeckEntity;
import com.learninge.app.data.entity.ExamQuestionEntity;
import com.learninge.app.data.entity.ExamTestEntity;
import com.learninge.app.data.entity.LanguageEntity;
import com.learninge.app.data.entity.WordEntity;
import com.learninge.app.data.io.SeedContent.SeedDeck;
import com.learninge.app.data.io.SeedContent.SeedExam;
import com.learninge.app.data.io.SeedContent.SeedLanguage;
import com.learninge.app.data.io.SeedContent.SeedQuestion;
import com.learninge.app.data.io.SeedContent.SeedWord;
import com.learninge.app.domain.rules.TextNormalizer;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Ghi nội dung có sẵn (seed hoặc tải từ server) vào CSDL; sửa tại chỗ theo mã nên tiến độ học không mất. Nơi gọi mở
 * giao dịch.
 */
public final class ContentWriter {
    private final AppDatabase database;
    private final Clock clock;

    public ContentWriter(AppDatabase database, Clock clock) {
        this.database = database;
        this.clock = clock;
    }

    public void putLanguage(SeedLanguage language) {
        LanguageEntity row = new LanguageEntity();
        row.code = language.code();
        row.nameVi = language.nameVi();
        row.ttsLocale = language.ttsLocale();
        row.readingLabel = language.readingLabel();
        row.sortOrder = language.sortOrder();
        database.languageDao().save(row);
    }

    public void putDeck(SeedDeck deck) {
        long now = clock.millis();
        // Sửa trên dòng cũ để giữ id, khóa ngoại không đứt.
        DeckEntity found = database.deckDao().findByUuid(deck.code());
        DeckEntity row = found != null ? found : new DeckEntity();
        row.uuid = deck.code();
        row.code = deck.code();
        row.name = deck.name();
        row.nameNorm = TextNormalizer.normalize(deck.name());
        row.description = deck.description();
        row.languageCode = deck.language();
        row.level = deck.level();
        row.icon = deck.icon();
        row.examTag = deck.examTag();
        row.sortOrder = deck.sortOrder();
        row.createdAt = now;
        row.updatedAt = now;
        row.deleted = deck.isRetired();
        row.dirty = false;
        if (found == null) {
            row.id = database.deckDao().insert(row);
        } else {
            database.deckDao().update(row);
        }

        // Từ bị bỏ khỏi file thì chỉ đánh dấu xóa vì tiến độ học còn trỏ tới.
        database.wordDao().hideByDeck(row.id);
        int order = 0;
        for (SeedWord word : deck.words()) {
            // Bộ ngừng dùng thì ẩn luôn từ để không còn tới hạn ôn, vẫn giữ tiến độ phòng khi mở lại.
            putWord(row.id, deck.language(), ++order, word, deck.isRetired(), now);
        }
        installed("deck:" + deck.code(), deck.version());
    }

    private void putWord(long deckId, String language, int order, SeedWord word, boolean isHidden, long now) {
        WordEntity found = database.wordDao().findByUuid(word.uid());
        WordEntity row = found != null ? found : new WordEntity();
        row.uuid = word.uid();
        row.deckId = deckId;
        row.term = word.term();
        row.reading = word.reading();
        row.partOfSpeech = word.partOfSpeech();
        row.meaningVi = word.meaning();
        row.example = word.example();
        row.exampleTranslation = word.exampleTranslation();
        row.searchTerm = TextNormalizer.searchKey(word.term(), language);
        row.searchReading = word.reading() == null ? null : TextNormalizer.stripMarks(word.reading());
        row.searchMeaning = TextNormalizer.stripMarks(word.meaning());
        row.sortOrder = order;
        row.createdAt = now;
        row.updatedAt = now;
        row.deleted = isHidden;
        row.dirty = false;
        if (found == null) {
            database.wordDao().insert(row);
        } else {
            database.wordDao().update(row);
        }
    }

    public void putExam(SeedExam exam) {
        ExamTestEntity found = database.examDao().findTestRow(exam.code());
        ExamTestEntity row = found != null ? found : new ExamTestEntity();
        row.code = exam.code();
        row.examTag = exam.examTag();
        row.title = exam.title();
        row.partLabel = exam.partLabel();
        row.questionCount = exam.questions().size();
        row.durationSec = exam.durationSec();
        row.description = exam.description();
        row.sortOrder = exam.sortOrder();
        row.retired = exam.isRetired();
        if (found == null) {
            row.id = database.examDao().insert(row);
        } else {
            database.examDao().update(row);
        }
        List<Integer> numbers = new ArrayList<>();
        for (SeedQuestion question : exam.questions()) {
            putQuestion(row.id, question);
            numbers.add(question.number());
        }
        // Bỏ theo số câu thật, không theo số lượng: số câu có thể không liên tục.
        database.examDao().deleteQuestionsExcept(row.id, numbers);
        installed("exam:" + exam.code(), exam.version());
    }

    private void putQuestion(long testId, SeedQuestion question) {
        ExamQuestionEntity row = new ExamQuestionEntity();
        row.testId = testId;
        row.number = question.number();
        row.passage = question.passage();
        row.question = question.question();
        row.optionsJson = question.optionsJson();
        row.correctIndex = question.correctIndex();
        row.explanation = question.explanation();
        row.wordId = wordIdOf(question);
        Long id = database.examDao().findQuestionId(testId, question.number());
        if (id == null) {
            database.examDao().insert(row);
        } else {
            row.id = id;
            database.examDao().update(row);
        }
    }

    private Long wordIdOf(SeedQuestion question) {
        if (question.wordUid() != null) {
            WordEntity word = database.wordDao().findByUuid(question.wordUid());
            return word == null ? null : Long.valueOf(word.id);
        }
        if (question.deckCode() == null || question.term() == null) {
            return null;
        }
        return database.wordDao().findIdInBuiltin(question.deckCode(), TextNormalizer.stripMarks(question.term()));
    }

    /**
     * true nếu mục chưa cài hoặc bản đã cài cũ hơn.
     */
    public boolean isNewer(String key, long version) {
        Long installed = database.contentDao().findVersion(key);
        return installed == null || installed < version;
    }

    /**
     * Ghi lại phiên bản đã cài.
     */
    public void installed(String key, long version) {
        ContentVersionEntity row = new ContentVersionEntity();
        row.itemKey = key;
        row.version = version;
        row.installedAt = clock.millis();
        database.contentDao().saveVersion(row);
    }
}
