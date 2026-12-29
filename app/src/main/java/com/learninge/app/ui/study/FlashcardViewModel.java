package com.learninge.app.ui.study;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.learninge.app.core.ErrorCode;
import com.learninge.app.core.Result;
import com.learninge.app.data.model.ActivityType;
import com.learninge.app.data.model.SessionSummary;
import com.learninge.app.data.model.TodaySession;
import com.learninge.app.data.model.WordDetail;
import com.learninge.app.domain.StudyService;
import com.learninge.app.ui.common.BaseViewModel;

import java.util.ArrayList;
import java.util.List;

/**
 * Một phiên thẻ; giữ trạng thái qua xoay màn hình.
 */
public class FlashcardViewModel extends BaseViewModel {

    /**
     * @param reviewCount số thẻ ôn tập đứng đầu {@code cards}; phần còn lại là từ mới
     * @param error       null khi đang học bình thường
     */
    record State(List<WordDetail> cards, int reviewCount, int index, boolean isFlipped, ErrorCode error) {

        WordDetail card() {
            return cards.get(index);
        }

        boolean isReview() {
            return index < reviewCount;
        }
    }

    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final MutableLiveData<SessionSummary> finished = new MutableLiveData<>();
    private StudySource source;
    private long deckId;
    private int remembered;
    private int forgotten;
    private int streakBefore;
    private List<Integer> boxesBefore;
    private boolean isSaving;
    private boolean isFinished;

    public FlashcardViewModel(@NonNull Application application) {
        super(application);
    }

    LiveData<State> state() {
        return state;
    }

    LiveData<SessionSummary> finished() {
        return finished;
    }

    void start(StudySource chosenSource, long chosenDeckId) {
        if (source != null) {
            return;
        }
        source = chosenSource;
        deckId = chosenSource == StudySource.REVIEW ? StudyService.NO_DECK : chosenDeckId;
        services.executors().dbRead().execute(() -> {
            StudyService study = services.studyService();
            List<WordDetail> cards = List.of();
            int reviewCount = 0;
            ErrorCode error = null;
            if (source == StudySource.TODAY) {
                Result<TodaySession> today = study.todaySession(deckId);
                if (today.isOk()) {
                    cards = new ArrayList<>(today.value.due());
                    cards.addAll(today.value.fresh());
                    reviewCount = today.value.due().size();
                }
                error = today.error;
            } else {
                Result<List<WordDetail>> found = source == StudySource.NEW ? study.newSession(deckId)
                        : source == StudySource.TODAY_NEW ? study.todayNewWords(deckId)
                        : source == StudySource.DECK_REVIEW ? study.deckReviewSession(deckId) : study.reviewSession();
                if (found.isOk()) {
                    cards = found.value;
                    reviewCount = isReviewSource() ? cards.size() : 0;
                }
                error = found.error;
            }
            boxesBefore = study.boxCounts();
            streakBefore = study.currentStreak();
            state.postValue(new State(cards, reviewCount, 0, false, error));
        });
    }

    void flip() {
        State current = state.getValue();
        if (current != null && current.error() == null && !isSaving) {
            state.setValue(new State(current.cards(), current.reviewCount(), current.index(), !current.isFlipped(),
                    null));
        }
    }

    void rate(boolean isRemembered) {
        State current = state.getValue();
        if (current == null || !current.isFlipped() || isSaving) {
            return;
        }
        isSaving = true;
        services.executors().dbWrite().execute(() -> {
            long wordId = current.card().item().word().id();
            Result<Integer> saved = source == StudySource.DECK_REVIEW
                    ? services.studyService().rateExtraReview(wordId, isRemembered)
                    : services.studyService().rate(wordId, isRemembered);
            services.executors().main().execute(() -> onRated(current, isRemembered, saved));
        });
    }

    private void onRated(State current, boolean isRemembered, Result<Integer> saved) {
        isSaving = false;
        if (!saved.isOk()) {
            state.setValue(new State(current.cards(), current.reviewCount(), current.index(), true, saved.error));
            state.setValue(current);
            return;
        }
        if (isRemembered) {
            remembered++;
        } else {
            forgotten++;
        }
        if (current.index() + 1 < current.cards().size()) {
            state.setValue(new State(current.cards(), current.reviewCount(), current.index() + 1, false, null));
        } else {
            finish();
        }
    }

    @Override
    protected void onCleared() {
        if (!isFinished && remembered + forgotten > 0) {
            services.executors().dbWrite().execute(() -> {
                services.studyService().leaveSession(remembered, forgotten);
                services.syncScheduler().onActivityFinished();
            });
        }
    }

    private boolean isReviewSource() {
        return source == StudySource.REVIEW || source == StudySource.DECK_REVIEW;
    }

    private void finish() {
        isSaving = true;
        isFinished = true;
        State last = state.getValue();
        int reviewed = last == null ? 0 : last.reviewCount();
        int learned = last == null ? 0 : last.cards().size() - reviewed;
        services.executors().dbWrite().execute(() -> {
            StudyService study = services.studyService();
            Result<SessionSummary> summary = source == StudySource.TODAY
                    ? study.finishTodaySession(deckId, reviewed, learned, remembered, forgotten, streakBefore,
                    boxesBefore)
                    // Ôn riêng một bộ ghi như ôn tập chung, không đổi bộ "Học tiếp" của Trang chủ.
                    : isReviewSource() ? study.finishSession(ActivityType.REVIEW, StudyService.NO_DECK, remembered,
                    forgotten, streakBefore, boxesBefore)
                    : study.finishSession(ActivityType.LEARN, deckId, remembered, forgotten, streakBefore, boxesBefore);
            if (summary.isOk()) {
                services.syncScheduler().onActivityFinished();
                finished.postValue(summary.value);
            } else {
                state.postValue(new State(List.of(), 0, 0, false, summary.error));
            }
        });
    }
}
