package com.learninge.app.ui.practice;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.learninge.app.R;
import com.learninge.app.core.ErrorCode;
import com.learninge.app.core.Result;
import com.learninge.app.data.model.DeckSummary;
import com.learninge.app.data.model.QuizAnswerInput;
import com.learninge.app.data.model.WordItem;
import com.learninge.app.domain.StudyService;
import com.learninge.app.domain.rules.AnswerChecker;
import com.learninge.app.domain.rules.QuizGenerator;
import com.learninge.app.domain.rules.QuizQuestionType;
import com.learninge.app.sync.SyncScheduler;
import com.learninge.app.ui.common.BaseViewModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Quiz chủ đề: 10 câu, 5 dạng xoay vòng, chấm theo dạng, sai thì đưa thẻ về hộp 1.
 */
public class QuizViewModel extends BaseViewModel {

    static final int SESSION_SIZE = 10;
    /** Chủ đề dưới ngưỡng này thì bổ sung nhiễu từ kho chung. */
    private static final int MIN_NOISE_SOURCE = 12;
    private static final int EXTRA_NOISE_LIMIT = 30;
    private static final long AUTO_NEXT_CORRECT_MS = 1500;
    private static final long AUTO_NEXT_WRONG_MS = 3000;

    /**
     * Trạng thái một câu đang hiển thị.
     *
     * @param prompt văn bản chính của câu hỏi (đã chọn theo dạng câu)
     * @param clue   dòng gợi ý dưới văn bản chính (phiên âm, nghĩa, độ dài từ), null nếu không có
     * @param hint   lời dặn của dạng câu, luôn có
     * @param ttsLocale giọng đọc của từ, null nếu không rõ ngôn ngữ
     */
    record State(QuizQuestionType type, String prompt, String clue, String term, String reading, String example,
                 String exampleTranslation, List<String> options, List<String> tokens, String hint,
                 int index, int total, Integer selectedIndex, boolean answered, boolean correct,
                 String correctAnswer, String userAnswer, String ttsLocale) {
    }

    record Finished(long attemptId, int correct, int total, String deckName) {
    }

    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final MutableLiveData<Finished> finished = new MutableLiveData<>();
    private final MutableLiveData<Integer> error = new MutableLiveData<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<QuizAnswerInput> recordedAnswers = new ArrayList<>();
    private final Map<Long, QuizGenerator.Candidate> candidates = new HashMap<>();
    private Map<Long, String> ttsLocales = Map.of();

    private List<QuizGenerator.Question> questions;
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

    LiveData<State> state() {
        return state;
    }

    LiveData<Finished> finished() {
        return finished;
    }

    LiveData<Integer> error() {
        return error;
    }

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
            String level = levelOf(deckId);
            String deckKey = String.valueOf(deckId);
            List<QuizGenerator.Candidate> pool = new ArrayList<>(result.value.size());
            candidates.clear();
            ttsLocales = services.deckService().ttsLocales(result.value);
            for (WordItem item : result.value) {
                QuizGenerator.Candidate candidate = new QuizGenerator.Candidate(
                        item.word().id(), item.word().term(), item.word().reading(), item.word().meaning(),
                        item.word().example(), item.word().exampleTranslation(),
                        item.box() == null ? 0 : item.box(), deckKey, level);
                pool.add(candidate);
                candidates.put(candidate.wordId(), candidate);
            }
            List<QuizGenerator.Candidate> noise = new ArrayList<>(pool);
            if (pool.size() < MIN_NOISE_SOURCE) {
                // Chủ đề ít từ: bổ sung từ nhiễu cùng cấp độ từ kho từ chung để đủ 4 lựa chọn.
                Result<List<WordItem>> extra = services.deckService()
                        .listDistractorWords(deckId, level, EXTRA_NOISE_LIMIT);
                if (extra.isOk()) {
                    for (WordItem item : extra.value) {
                        noise.add(new QuizGenerator.Candidate(
                                item.word().id(), item.word().term(), item.word().reading(),
                                item.word().meaning(), item.word().example(),
                                item.word().exampleTranslation(), 0,
                                String.valueOf(item.word().deckId()), level));
                    }
                }
            }
            List<QuizGenerator.Question> generated = QuizGenerator.generate(
                    pool, noise, SESSION_SIZE, new Random());
            if (generated.isEmpty()) {
                error.postValue(R.string.quiz_too_few_words);
                return;
            }
            questions = generated;
            current = 0;
            correctCount = 0;
            answered = false;
            startTime = System.currentTimeMillis();
            postCurrent();
        });
    }

    private String levelOf(long deckId) {
        Result<DeckSummary> deck = services.deckService().getDeck(deckId);
        return deck.isOk() ? deck.value.deck().level() : null;
    }

    /**
     * Trắc nghiệm và nghe chọn từ: {@code optionIndex} là lựa chọn người dùng chạm.
     */
    void select(int optionIndex) {
        if (answered || finishing || questions == null) {
            return;
        }
        QuizGenerator.Question question = questions.get(current);
        if (optionIndex < 0 || optionIndex >= question.options().size()) {
            return;
        }
        submit(question.options().get(optionIndex), optionIndex);
    }

    /**
     * Câu điền từ: chấm (bỏ khoảng trắng hai đầu, không phân biệt hoa/thường).
     */
    void submitText(@Nullable String text) {
        if (answered || finishing || questions == null) {
            return;
        }
        submit(text == null ? "" : text, null);
    }

    /**
     * Câu sắp xếp: ghép các token theo đúng thứ tự người dùng đã chọn.
     */
    void submitOrder(@NonNull List<String> tokens) {
        if (answered || finishing || questions == null || tokens.isEmpty()) {
            return;
        }
        submit(String.join(" ", tokens), null);
    }

    private void submit(@Nullable String userAnswer, @Nullable Integer selectedIndex) {
        if (answered || finishing || questions == null) {
            return;
        }
        QuizGenerator.Question question = questions.get(current);
        answered = true;
        boolean isCorrect = AnswerChecker.isCorrect(question.type(), userAnswer, question);
        if (isCorrect) {
            correctCount++;
        }
        recordedAnswers.add(new QuizAnswerInput(question.wordId(), question.type().name(), question.prompt(),
                userAnswer == null ? "" : userAnswer, question.answer(), isCorrect));
        state.setValue(stateOf(question, selectedIndex, true, isCorrect, userAnswer));

        long wordId = question.wordId();
        StudyService studyService = services.studyService();
        services.executors().dbWrite().execute(() -> studyService.rateExtraReview(wordId, isCorrect));

        long delay = isCorrect ? AUTO_NEXT_CORRECT_MS : AUTO_NEXT_WRONG_MS;
        handler.postDelayed(this::next, delay);
    }

    private void next() {
        if (questions == null || finishing) {
            return;
        }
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
        QuizGenerator.Question question = questions.get(current);
        state.postValue(stateOf(question, null, false, false, null));
    }

    private State stateOf(QuizGenerator.Question question, @Nullable Integer selectedIndex, boolean isAnswered,
                          boolean isCorrect, @Nullable String userAnswer) {
        QuizGenerator.Candidate word = candidates.get(question.wordId());
        String term = word == null ? question.answer() : word.term();
        String reading = word == null ? null : word.reading();
        String meaning = word == null ? null : word.meaning();
        String example = word == null ? null : word.example();
        String exampleTranslation = word == null ? null : word.exampleTranslation();
        String prompt;
        String clue = null;
        int hint;
        switch (question.type()) {
            case MCQ_TERM_MEANING:
                prompt = term;
                clue = reading;
                hint = R.string.quiz_type_term_meaning;
                break;
            case MCQ_MEANING_TERM:
                prompt = meaning;
                hint = R.string.quiz_type_meaning_term;
                break;
            case LISTEN:
                prompt = null;
                hint = R.string.quiz_type_listen;
                break;
            case FILL:
                prompt = question.prompt();
                clue = fillClue(meaning, question.answer());
                hint = R.string.quiz_type_fill;
                break;
            case REORDER:
            default:
                // QuizGenerator đã chọn gợi ý khác đáp án: bản dịch của câu, hoặc từ kèm nghĩa khi chỉ có bản dịch.
                prompt = question.prompt();
                hint = isBlank(example) || isBlank(exampleTranslation) ? R.string.quiz_type_reorder_word
                        : R.string.quiz_type_reorder;
                break;
        }
        return new State(question.type(), prompt, isBlank(clue) ? null : clue, term, reading, example,
                exampleTranslation,
                question.options(), question.tokens(), getApplication().getString(hint), current, questions.size(),
                selectedIndex,
                isAnswered, isCorrect, question.answer(), userAnswer, ttsLocales.get(question.wordId()));
    }

    // Nghĩa của từ cần điền và số chữ cái của nó, để người học không phải đoán mò.
    private String fillClue(@Nullable String meaning, String answer) {
        String mask = QuizGenerator.mask(answer);
        return isBlank(meaning) ? mask : getApplication().getString(R.string.quiz_fill_clue, meaning.strip(), mask);
    }

    private static boolean isBlank(@Nullable String text) {
        return text == null || text.isBlank();
    }

    @Override
    protected void onCleared() {
        handler.removeCallbacksAndMessages(null);
        super.onCleared();
    }
}
