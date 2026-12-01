package com.learninge.app.ui.practice;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.learninge.app.R;
import com.learninge.app.core.ErrorCode;
import com.learninge.app.core.Result;
import com.learninge.app.data.model.QuizAnswerInput;
import com.learninge.app.data.model.Word;
import com.learninge.app.data.model.WordItem;
import com.learninge.app.domain.StudyService;
import com.learninge.app.sync.SyncScheduler;
import com.learninge.app.ui.common.BaseViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * SCR-13 Quiz chủ đề: 1 câu/lần, 4 đáp án, tự động next sau 1.5s.
 */
public class QuizViewModel extends BaseViewModel {

    static final int SESSION_SIZE = 10;
    private static final long AUTO_NEXT_CORRECT_MS = 1500;
    private static final long AUTO_NEXT_WRONG_MS = 3000;

    record Question(long wordId, String term, String reading, String example, String exampleTranslation,
                    List<String> options, int correctIndex) {}

    record State(Question question, int index, int total, Integer selectedIndex, Boolean isCorrect) {}

    record Finished(long attemptId, int correct, int total, String deckName) {}

    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final MutableLiveData<Finished> finished = new MutableLiveData<>();
    private final MutableLiveData<Integer> error = new MutableLiveData<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<QuizAnswerInput> recordedAnswers = new ArrayList<>();

    private List<Question> questions;
    private int current;
    private int correctCount;
    private boolean answered;
    private boolean finishing;
    private String deckName;
    private long deckId;
    private long startTime;

    public QuizViewModel(@NonNull Application application) {
        super(application);
    }

    LiveData<State> state() { return state; }
    LiveData<Finished> finished() { return finished; }
    LiveData<Integer> error() { return error; }

    void start(long deckId, String deckName) {
        if (questions != null) {
            return;
        }
        this.deckId = deckId;
        this.deckName = deckName;
        this.finishing = false;
        this.recordedAnswers.clear();
        services.executors().dbRead().execute(() -> {
            Result<List<WordItem>> result = services.deckService().listWords(deckId);
            if (!result.isOk()) {
                error.postValue(result.error == ErrorCode.NOT_FOUND
                        ? R.string.error_not_found
                        : R.string.error_generic);
                return;
            }
            if (result.value.size() < 2) {
                error.postValue(R.string.quiz_too_few_words);
                return;
            }
            List<WordItem> words = new ArrayList<>(result.value);
            Collections.shuffle(words);
            int size = Math.min(SESSION_SIZE, words.size());
            List<Question> qs = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                qs.add(buildQuestion(words, i, words));
            }
            questions = qs;
            current = 0;
            correctCount = 0;
            answered = false;
            startTime = System.currentTimeMillis();
            postCurrent();
        });
    }

    private Question buildQuestion(List<WordItem> sessionWords, int idx, List<WordItem> allWords) {
        Word correct = sessionWords.get(idx).word();
        String correctMeaning = correct.meaning() != null ? correct.meaning() : "—";
        // Xoay vòng ứng viên nhiễu từ (idx + 1) để tránh trùng nghĩa đúng hoặc lặp y hệt ở các câu sau.
        List<String> distractors = new ArrayList<>();
        int total = allWords.size();
        for (int offset = 1; offset < total && distractors.size() < 3; offset++) {
            String meaning = allWords.get((idx + offset) % total).word().meaning();
            if (meaning != null && !meaning.isBlank()
                    && !meaning.equals(correctMeaning)
                    && !distractors.contains(meaning)) {
                distractors.add(meaning);
            }
        }
        while (distractors.size() < 3) {
            distractors.add("—"); // fallback if deck has very few words
        }
        List<String> options = new ArrayList<>(distractors.subList(0, 3));
        // Insert correct answer at random position
        int correctPos = (int) (Math.random() * 4);
        options.add(correctPos, correctMeaning);
        return new Question(correct.id(), correct.term(), correct.reading(), correct.example(),
                correct.exampleTranslation(), options, correctPos);
    }

    void select(int optionIndex) {
        if (answered || finishing || questions == null) return;
        answered = true;
        Question q = questions.get(current);
        boolean isCorrect = optionIndex == q.correctIndex();
        if (isCorrect) correctCount++;
        String userAnswer = q.options().get(optionIndex);
        String correctAnswer = q.options().get(q.correctIndex());
        recordedAnswers.add(new QuizAnswerInput(
                q.wordId(), "MC_EN_VI", q.term(), userAnswer, correctAnswer, isCorrect));
        state.setValue(new State(q, current, questions.size(), optionIndex, isCorrect));
        long wordId = q.wordId();
        StudyService studyService = services.studyService();
        services.executors().dbWrite().execute(() -> studyService.rate(wordId, isCorrect));
        long delay = isCorrect ? AUTO_NEXT_CORRECT_MS : AUTO_NEXT_WRONG_MS;
        handler.postDelayed(this::next, delay);
    }

    private void next() {
        if (questions == null || finishing) return;
        current++;
        if (current >= questions.size()) {
            finishing = true;
            int total = questions.size();
            int correct = correctCount;
            String name = deckName;
            int durationSec = (int) Math.max(1, (System.currentTimeMillis() - startTime) / 1000);
            String attemptUuid = UUID.randomUUID().toString();
            List<QuizAnswerInput> snapshot = new ArrayList<>(recordedAnswers);
            StudyService studyService = services.studyService();
            SyncScheduler syncScheduler = services.syncScheduler();
            services.executors().dbWrite().execute(() -> {
                Result<Long> res = studyService.finishQuiz(
                        deckId, attemptUuid, correct, total, durationSec, snapshot);
                syncScheduler.onActivityFinished();
                long attemptId = res.isOk() && res.value != null ? res.value : -1L;
                finished.postValue(new Finished(attemptId, correct, total, name));
            });
            return;
        }
        answered = false;
        postCurrent();
    }

    private void postCurrent() {
        state.postValue(new State(questions.get(current), current, questions.size(), null, null));
    }

    @Override
    protected void onCleared() {
        handler.removeCallbacksAndMessages(null);
        super.onCleared();
    }
}
