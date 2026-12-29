package com.learninge.app.domain;

import android.database.SQLException;

import com.learninge.app.core.ErrorCode;
import com.learninge.app.core.Result;
import com.learninge.app.core.SessionStore;
import com.learninge.app.data.dao.DeckDao;
import com.learninge.app.data.dao.FavoriteDao;
import com.learninge.app.data.dao.SettingsDao;
import com.learninge.app.data.dao.WordDao;
import com.learninge.app.data.model.Deck;
import com.learninge.app.data.model.DeckSummary;
import com.learninge.app.data.model.Language;
import com.learninge.app.data.model.Settings;
import com.learninge.app.data.model.WordDetail;
import com.learninge.app.data.model.WordItem;
import com.learninge.app.domain.rules.LeitnerScheduler;
import com.learninge.app.domain.rules.TopicStars;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Bộ từ và từ. Phương thức đọc gọi trên {@code dbRead}, phương thức ghi trên {@code dbWrite}.
 */
public class DeckService {
    /**
     * Khóa của bộ ảo "Yêu thích": gom các từ có trái tim, chỉ đọc.
     */
    public static final long FAVORITES = -2;
    public static final String FAVORITES_NAME = "Yêu thích";

    // Chủ đề là bộ có sẵn mã Txx; Xxx là bộ luyện thi, Jxx là bộ tiếng Nhật.
    private static final String TOPIC_PREFIX = "T";

    private final DeckDao decks;
    private final WordDao words;
    private final SettingsDao settings;
    private final FavoriteDao favorites;
    private final LanguageRegistry languages;
    private final SessionStore session;
    private final Clock clock;

    public DeckService(DeckDao decks, WordDao words, SettingsDao settings, FavoriteDao favorites,
                       LanguageRegistry languages, SessionStore session, Clock clock) {
        this.decks = decks;
        this.words = words;
        this.settings = settings;
        this.favorites = favorites;
        this.languages = languages;
        this.session = session;
        this.clock = clock;
    }

    /**
     * Mọi bộ có sẵn; tham số null = không lọc.
     */
    public Result<List<DeckSummary>> listBuiltinDecks(String level, String examTag) {
        try {
            return Result.ok(decks.listBuiltin(session.userId(), today(), level, examTag));
        } catch (SQLException failed) {
            return Result.error(ErrorCode.DB, failed.getMessage());
        }
    }

    /**
     * Chủ đề của màn Chủ đề.
     */
    public Result<List<DeckSummary>> listTopics(String level) {
        Result<List<DeckSummary>> all = listBuiltinDecks(level, null);
        return all.isOk() ? Result.ok(all.value.stream()
                .filter(item -> item.deck().code() != null && item.deck().code().startsWith(TOPIC_PREFIX))
                .collect(Collectors.toList())) : all;
    }

    /**
     * Nguồn từ mới của phiên hôm nay: bộ đang học, rồi các chủ đề đứng sau nó đã mở khóa và còn từ mới. Nhờ vậy số
     * từ mới Trang chủ báo chỉ phụ thuộc mục tiêu ngày, không nhảy theo số từ còn lại của chủ đề vừa mở. Bộ không phải
     * chủ đề (bộ tự tạo, luyện thi) thì chỉ có chính nó.
     *
     * @param builtin mọi bộ có sẵn theo thứ tự hiển thị
     */
    public static List<DeckSummary> continueDecks(DeckSummary last, List<DeckSummary> builtin, String userLevel) {
        List<DeckSummary> result = new ArrayList<>();
        if (last == null) {
            return result;
        }
        result.add(last);
        if (!isTopic(last.deck())) {
            return result;
        }
        boolean isAfterLast = false;
        for (DeckSummary item : builtin) {
            if (item.deck().id() == last.deck().id()) {
                isAfterLast = true;
            } else if (isAfterLast && isTopic(item.deck()) && item.newWords() > 0
                    && TopicStars.isUnlocked(item.deck().level(), userLevel)) {
                result.add(item);
            }
        }
        return result;
    }

    public static int newWordsOf(List<DeckSummary> sources) {
        int total = 0;
        for (DeckSummary item : sources) {
            total += Math.max(0, item.newWords());
        }
        return total;
    }

    private static boolean isTopic(Deck deck) {
        return deck.code() != null && deck.code().startsWith(TOPIC_PREFIX);
    }

    /**
     * Màn Bộ của tôi: "Yêu thích", bộ của người dùng, rồi bộ có sẵn không phải chủ đề (luyện thi, tiếng Nhật).
     */
    public Result<List<DeckSummary>> listMyDecks() {
        try {
            List<DeckSummary> result = new ArrayList<>();
            result.add(favorites());
            result.addAll(decks.listOwned(session.userId(), today()));
            for (DeckSummary builtin : decks.listBuiltin(session.userId(), today(), null, null)) {
                if (!builtin.deck().code().startsWith(TOPIC_PREFIX)) {
                    result.add(builtin);
                }
            }
            return Result.ok(result);
        } catch (SQLException failed) {
            return Result.error(ErrorCode.DB, failed.getMessage());
        }
    }

    private DeckSummary favorites() {
        List<WordItem> items = words.listFavorites(session.userId());
        String today = today();
        int mastered = 0;
        int learning = 0;
        int due = 0;
        for (WordItem item : items) {
            mastered += item.status() == LeitnerScheduler.Status.MASTERED ? 1 : 0;
            learning += item.status() == LeitnerScheduler.Status.LEARNING ? 1 : 0;
            due += item.nextReviewDate() != null && item.nextReviewDate().compareTo(today) <= 0 ? 1 : 0;
        }
        Deck deck = new Deck(FAVORITES, "", null, null, FAVORITES_NAME, null, "en", null, null, null, false, 0);
        return new DeckSummary(deck, items.size(), mastered, learning, due);
    }

    /**
     * Cấp độ trong cài đặt, là bộ lọc mặc định của màn Chủ đề.
     */
    public String userLevel() {
        Settings found = settings.find(session.userId());
        return found == null ? null : found.level();
    }

    /**
     * Mục tiêu từ mới mỗi ngày.
     */
    public int dailyGoal() {
        Settings found = settings.find(session.userId());
        return found == null ? 0 : found.dailyGoal();
    }

    public Result<DeckSummary> getDeck(long deckId) {
        try {
            DeckSummary found = deckId == FAVORITES ? favorites()
                    : decks.findSummary(session.userId(), today(), deckId);
            return found == null ? Result.error(ErrorCode.NOT_FOUND) : Result.ok(found);
        } catch (SQLException failed) {
            return Result.error(ErrorCode.DB, failed.getMessage());
        }
    }

    /**
     * Từ cùng cấp độ (hoặc cùng ngôn ngữ khi bộ không có cấp độ như bộ tự tạo / Yêu thích) ở các bộ có sẵn khác,
     * dùng bổ sung đáp án nhiễu khi bộ hiện tại quá ít từ.
     */
    public Result<List<WordItem>> listDistractorWords(long deckId, String level, int limit) {
        if (limit <= 0) {
            return Result.ok(new ArrayList<>());
        }
        try {
            if (level != null && !level.isBlank()) {
                List<WordItem> byLevel = words.listRandomByLevel(session.userId(), level, deckId, limit);
                if (!byLevel.isEmpty()) {
                    return Result.ok(byLevel);
                }
            }
            String languageCode = resolveDistractorLanguage(deckId);
            return Result.ok(words.listRandomByLanguage(session.userId(), languageCode, deckId, limit));
        } catch (SQLException failed) {
            return Result.error(ErrorCode.DB, failed.getMessage());
        }
    }

    private String resolveDistractorLanguage(long deckId) {
        long userId = session.userId();
        if (deckId == FAVORITES) {
            List<WordItem> favs = words.listFavorites(userId);
            if (!favs.isEmpty()) {
                DeckSummary firstDeck = decks.findSummary(userId, today(), favs.get(0).word().deckId());
                if (firstDeck != null && firstDeck.deck().languageCode() != null
                        && !firstDeck.deck().languageCode().isBlank()) {
                    return firstDeck.deck().languageCode();
                }
            }
            return "en";
        }
        DeckSummary deck = decks.findSummary(userId, today(), deckId);
        if (deck != null && deck.deck().languageCode() != null && !deck.deck().languageCode().isBlank()) {
            return deck.deck().languageCode();
        }
        return "en";
    }

    public Result<List<WordItem>> listWords(long deckId) {
        if (deckId == FAVORITES) {
            return Result.ok(words.listFavorites(session.userId()));
        }
        Result<DeckSummary> deck = getDeck(deckId);
        return deck.isOk() ? Result.ok(words.listByDeck(session.userId(), deckId)) : Result.errorOf(deck);
    }

    public List<WordItem> searchWords(String query) {
        return words.search(session.userId(), query);
    }

    /**
     * Màn Tra từ, chip "Yêu thích": chỉ tìm trong các từ đã đánh dấu tim.
     */
    public List<WordItem> searchFavorites(String query) {
        return words.searchFavorites(session.userId(), query);
    }

    /**
     * Id bộ "Sổ tay" của người dùng: ưu tiên bộ mặc định ({@code is_default=1}, chưa xoá),
     * nếu chưa có thì lấy bộ tự tạo đầu tiên của người dùng; trả {@link DeckDao#NONE} nếu chưa có bộ nào.
     */
    public long findNotebookDeckId() {
        long userId = session.userId();
        long defaultId = decks.findDefaultDeckId(userId);
        if (defaultId != DeckDao.NONE) {
            return defaultId;
        }
        List<DeckSummary> owned = decks.listOwned(userId, today());
        return owned.isEmpty() ? DeckDao.NONE : owned.get(0).deck().id();
    }

    /**
     * Màn Tra từ, chip "Sổ tay": bộ mặc định của người dùng ({@code is_default=1}, chưa xoá),
     * hoặc bộ tự tạo đầu tiên nếu chưa có bộ mặc định.
     */
    public List<WordItem> listNotebookWords(String query) {
        long deckId = findNotebookDeckId();
        return deckId == DeckDao.NONE ? new ArrayList<>() : words.searchInDeck(session.userId(), deckId, query);
    }

    public Result<WordDetail> getWord(long wordId) {
        try {
            WordItem item = words.findById(session.userId(), wordId);
            if (item == null) {
                return Result.error(ErrorCode.NOT_FOUND);
            }
            Result<DeckSummary> deck = getDeck(item.word().deckId());
            return deck.isOk() ? Result.ok(new WordDetail(item, deck.value.deck(),
                    languages.get(deck.value.deck().languageCode()))) : Result.errorOf(deck);
        } catch (SQLException failed) {
            return Result.error(ErrorCode.DB, failed.getMessage());
        }
    }

    /**
     * Giọng đọc của từng từ (id từ → mã giọng), theo ngôn ngữ của bộ chứa từ đó vì "Yêu thích" trộn nhiều bộ.
     * Từ thiếu ngôn ngữ thì không có trong kết quả. Gọi trên {@code dbRead}.
     */
    public Map<Long, String> ttsLocales(List<WordItem> items) {
        Map<Long, String> byDeck = new HashMap<>();
        Map<Long, String> result = new HashMap<>();
        for (WordItem item : items) {
            String locale = byDeck.computeIfAbsent(item.word().deckId(), this::ttsLocaleOf);
            if (locale != null) {
                result.put(item.word().id(), locale);
            }
        }
        return result;
    }

    private String ttsLocaleOf(long deckId) {
        Result<DeckSummary> deck = getDeck(deckId);
        Language language = deck.isOk() ? languages.get(deck.value.deck().languageCode()) : null;
        return language == null ? null : language.ttsLocale();
    }

    /**
     * Đổi trạng thái yêu thích, trả trạng thái mới. Một câu lệnh nên không cần giao dịch riêng.
     */
    public Result<Boolean> toggleFavorite(long wordId) {
        try {
            long userId = session.userId();
            if (words.findById(userId, wordId) == null) {
                return Result.error(ErrorCode.NOT_FOUND);
            }
            boolean isFavorite = !favorites.isFavorite(userId, wordId);
            favorites.set(userId, wordId, isFavorite, clock.millis());
            return Result.ok(isFavorite);
        } catch (SQLException failed) {
            return Result.error(ErrorCode.DB, failed.getMessage());
        }
    }

    private String today() {
        return LocalDate.now(clock).toString();
    }
}
