package com.learninge.app.ui.deck;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.learninge.app.core.Result;
import com.learninge.app.data.model.DeckSummary;
import com.learninge.app.data.model.Language;
import com.learninge.app.data.model.Word;
import com.learninge.app.data.model.WordDetail;
import com.learninge.app.data.repo.DeckRepository;
import com.learninge.app.domain.rules.WordInput;
import com.learninge.app.ui.common.BaseViewModel;

/**
 * Thêm/sửa từ.
 */
public class WordEditViewModel extends BaseViewModel {
    static final long NEW_WORD = -1;

    /**
     * @param word null khi thêm mới
     */
    record Form(DeckSummary deck, Language language, Word word) {
    }

    private final MutableLiveData<Form> form = new MutableLiveData<>();
    private final MutableLiveData<Result<Void>> saved = new MutableLiveData<>();
    private final MutableLiveData<String> suggestedPhonetic = new MutableLiveData<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final DeckRepository deckRepository;
    private final PhoneticLookupCoordinator phoneticCoordinator;

    public WordEditViewModel(@NonNull Application application) {
        super(application);
        deckRepository = services.deckRepository();
        phoneticCoordinator = new PhoneticLookupCoordinator(
                new PhoneticLookupCoordinator.Scheduler() {
                    @Override
                    public void postDelayed(Runnable task, long delayMillis) {
                        mainHandler.postDelayed(task, delayMillis);
                    }

                    @Override
                    public void remove(Runnable task) {
                        mainHandler.removeCallbacks(task);
                    }
                },
                (word, callback) -> services.executors().dbRead().execute(
                        () -> callback.onResult(deckRepository.findEnglishPhonetic(word))),
                suggestedPhonetic::postValue);
        phoneticCoordinator.setEnabled(false);
    }

    LiveData<Form> form() {
        return form;
    }

    LiveData<Result<Void>> saved() {
        return saved;
    }

    public LiveData<String> suggestedPhonetic() {
        return suggestedPhonetic;
    }

    public void onTermChanged(@Nullable String term) {
        phoneticCoordinator.onTermChanged(term);
    }

    void load(long deckId, long wordId) {
        services.executors().dbRead().execute(() -> {
            Result<DeckSummary> deck = services.deckService().getDeck(deckId);
            if (!deck.isOk()) {
                saved.postValue(Result.errorOf(deck));
                return;
            }
            boolean isEnglish = "en".equalsIgnoreCase(deck.value.deck().languageCode());
            if (isEnglish) {
                services.assetPhonetics().preloadAsync(services.executors().io());
            }
            mainHandler.post(() -> phoneticCoordinator.setEnabled(isEnglish));
            Result<WordDetail> word = wordId == NEW_WORD ? Result.ok(null) : services.deckService().getWord(wordId);
            form.postValue(new Form(deck.value, services.languages().get(deck.value.deck().languageCode()),
                    word.value == null ? null : word.value.item().word()));
        });
    }

    void save(long deckId, long wordId, WordInput input) {
        services.executors().dbWrite().execute(() -> {
            if (wordId != NEW_WORD) {
                saved.postValue(services.deckEditor().updateWord(wordId, input));
                return;
            }
            Result<Long> created = services.deckEditor().addWord(deckId, input);
            saved.postValue(created.isOk() ? Result.ok(null) : Result.errorOf(created));
        });
    }

    @Override
    protected void onCleared() {
        phoneticCoordinator.clear();
        mainHandler.removeCallbacksAndMessages(null);
    }
}
