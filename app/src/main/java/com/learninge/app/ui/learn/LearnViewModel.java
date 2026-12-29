package com.learninge.app.ui.learn;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.learninge.app.core.Result;
import com.learninge.app.data.model.DeckSummary;
import com.learninge.app.domain.DeckService;
import com.learninge.app.domain.rules.TopicStars;
import com.learninge.app.ui.common.BaseViewModel;

import java.util.List;

/**
 * Chủ đề theo cấp độ đã chọn và chế độ bản đồ màn Chủ đề.
 */
public class LearnViewModel extends BaseViewModel {

    /**
     * @param level null = tất cả
     */
    record State(
            String level,
            String userLevel,
            boolean isMapMode,
            Result<List<DeckSummary>> topics,
            Result<List<DeckSummary>> allTopics,
            DeckSummary activeTopic) {
    }

    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isDecksShown = new MutableLiveData<>(false);
    private String level;
    private boolean isLevelChosen;

    public LearnViewModel(@NonNull Application application) {
        super(application);
    }

    LiveData<State> state() {
        return state;
    }

    /**
     * false = "Chủ đề có sẵn", true = "Bộ của tôi".
     */
    LiveData<Boolean> isDecksShown() {
        return isDecksShown;
    }

    void showDecks(boolean isShown) {
        isDecksShown.setValue(isShown);
    }

    void setMapMode(boolean isMap) {
        if (services.sessionStore().isLearnMapMode() == isMap && state.getValue() != null) {
            return;
        }
        services.sessionStore().setLearnMapMode(isMap);
        load();
    }

    void chooseLevel(String chosen) {
        level = chosen;
        isLevelChosen = true;
        load();
    }

    /**
     * Đọc lại mỗi khi màn hình hiện để số "đã thuộc" luôn mới. Lần đầu lọc theo cấp độ trong cài đặt.
     */
    void load() {
        services.executors().dbRead().execute(() -> {
            DeckService decks = services.deckService();
            String userLevel = decks.userLevel();
            if (!isLevelChosen) {
                level = userLevel;
                isLevelChosen = true;
            }
            boolean isMapMode = services.sessionStore().isLearnMapMode();
            Result<List<DeckSummary>> allTopics = decks.listTopics(null);
            Result<List<DeckSummary>> gridTopics = level == null ? allTopics : decks.listTopics(level);
            DeckSummary active = allTopics.isOk() ? findActiveTopic(allTopics.value, userLevel) : null;
            state.postValue(new State(level, userLevel, isMapMode, gridTopics, allTopics, active));
        });
    }

    static DeckSummary findActiveTopic(List<DeckSummary> topics, String userLevel) {
        if (topics == null || topics.isEmpty()) {
            return null;
        }
        DeckSummary firstUnlockedIncomplete = null;
        DeckSummary firstUnlocked = null;
        for (DeckSummary item : topics) {
            if (!TopicStars.isUnlocked(item.deck().level(), userLevel)) {
                continue;
            }
            if (firstUnlocked == null) {
                firstUnlocked = item;
            }
            int learned = item.mastered() + item.learning();
            if (learned < item.total()) {
                if (firstUnlockedIncomplete == null) {
                    firstUnlockedIncomplete = item;
                }
                if (learned > 0) {
                    return item;
                }
            }
        }
        if (firstUnlockedIncomplete != null) {
            return firstUnlockedIncomplete;
        }
        return firstUnlocked != null ? firstUnlocked : topics.get(0);
    }
}
