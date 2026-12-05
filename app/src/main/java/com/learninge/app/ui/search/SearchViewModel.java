package com.learninge.app.ui.search;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.learninge.app.core.Result;
import com.learninge.app.data.model.DeckSummary;
import com.learninge.app.data.model.WordItem;
import com.learninge.app.domain.DeckService;
import com.learninge.app.ui.common.BaseViewModel;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tra từ: tìm theo term/phiên âm/nghĩa, lọc theo chip Kết quả / Yêu thích / Sổ tay.
 */
public class SearchViewModel extends BaseViewModel {

    @FunctionalInterface
    interface DeckIdCallback {
        void onResult(long deckId);
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SearchCoordinator coordinator = new SearchCoordinator(
            new SearchCoordinator.Scheduler() {
                @Override
                public void postDelayed(Runnable task, long delayMillis) {
                    handler.postDelayed(task, delayMillis);
                }

                @Override
                public void remove(Runnable task) {
                    handler.removeCallbacks(task);
                }
            },
            this::execute);

    private final MutableLiveData<List<WordItem>> results =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<SearchFilter> filter = new MutableLiveData<>(SearchFilter.RESULTS);
    /** Chỉ kết quả của lượt tìm mới nhất mới được hiển thị. */
    private final AtomicInteger generation = new AtomicInteger();

    private static final int DEFAULT_BROWSE_LIMIT = 200;

    public SearchViewModel(@NonNull Application application) {
        super(application);
    }

    LiveData<List<WordItem>> results() {
        return results;
    }

    LiveData<SearchFilter> filter() {
        return filter;
    }

    /**
     * Gõ trong ô tìm: debounce 250 ms.
     */
    void onQueryChanged(String query) {
        coordinator.onQueryChanged(query);
    }

    /**
     * Chọn chip lọc: tìm ngay, không debounce.
     */
    void setFilter(SearchFilter selected) {
        filter.setValue(selected);
        coordinator.onFilterChanged(selected);
    }

    /**
     * Bật/tắt yêu thích trên {@code dbWrite} rồi tải lại danh sách theo bộ lọc hiện tại.
     */
    void toggleFavorite(WordItem item) {
        services.executors().dbWrite().execute(() -> {
            services.deckService().toggleFavorite(item.word().id());
            execute(coordinator.filter(), coordinator.query());
        });
    }

    void openAddToNotebook(@NonNull DeckIdCallback onReady) {
        services.executors().dbRead().execute(() -> {
            long targetDeckId = findDefaultNotebookDeckId();
            handler.post(() -> onReady.onResult(targetDeckId));
        });
    }

    @Override
    protected void onCleared() {
        coordinator.clear();
        handler.removeCallbacksAndMessages(null);
    }

    private void execute(SearchFilter selected, String rawQuery) {
        String query = rawQuery == null ? "" : rawQuery.trim();
        int mine = generation.incrementAndGet();

        if (query.isEmpty() && selected == SearchFilter.RESULTS) {
            results.postValue(Collections.emptyList());
            return;
        }

        services.executors().dbRead().execute(() -> {
            List<WordItem> found;
            switch (selected) {
                case FAVORITES:
                    if (query.isEmpty()) {
                        Result<List<WordItem>> fav = services.deckService().listWords(DeckService.FAVORITES);
                        List<WordItem> raw = fav.isOk() && fav.value != null ? fav.value : Collections.emptyList();
                        found = capList(raw, DEFAULT_BROWSE_LIMIT);
                    } else {
                        found = services.deckService().searchFavorites(query);
                    }
                    break;

                case NOTEBOOK:
                    if (query.isEmpty()) {
                        long notebookDeckId = findDefaultNotebookDeckId();
                        if (notebookDeckId > 0) {
                            Result<List<WordItem>> nb = services.deckService().listWords(notebookDeckId);
                            List<WordItem> raw = nb.isOk() && nb.value != null ? nb.value : Collections.emptyList();
                            found = capList(raw, DEFAULT_BROWSE_LIMIT);
                        } else {
                            found = Collections.emptyList();
                        }
                    } else {
                        found = services.deckService().listNotebookWords(query);
                    }
                    break;

                default:
                    found = services.deckService().searchWords(query);
                    break;
            }

            if (generation.get() == mine) {
                results.postValue(found);
            }
        });
    }

    private long findDefaultNotebookDeckId() {
        Result<List<DeckSummary>> myDecks = services.deckService().listMyDecks();
        if (myDecks != null && myDecks.isOk() && myDecks.value != null) {
            for (DeckSummary summary : myDecks.value) {
                if (summary != null && summary.deck() != null && summary.deck().isDefault()) {
                    return summary.deck().id();
                }
            }
            for (DeckSummary summary : myDecks.value) {
                if (summary != null && summary.deck() != null && !summary.deck().isBuiltin()
                        && summary.deck().id() > 0) {
                    return summary.deck().id();
                }
            }
        }
        return -1L;
    }

    private static List<WordItem> capList(List<WordItem> list, int limit) {
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        return list.size() <= limit ? list : list.subList(0, limit);
    }
}