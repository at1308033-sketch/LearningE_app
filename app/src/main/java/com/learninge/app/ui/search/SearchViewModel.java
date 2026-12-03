package com.learninge.app.ui.search;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.learninge.app.data.model.WordItem;
import com.learninge.app.ui.common.BaseViewModel;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * SCR-18 Tra từ: tìm theo term/phiên âm/nghĩa, lọc theo chip Kết quả / Yêu thích / Sổ tay.
 */
class SearchViewModel extends BaseViewModel {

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

    SearchViewModel(@NonNull Application application) {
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

    @Override
    protected void onCleared() {
        coordinator.clear();
        handler.removeCallbacksAndMessages(null);
    }

    private void execute(SearchFilter selected, String rawQuery) {
        String query = rawQuery == null ? "" : rawQuery.trim();
        int mine = generation.incrementAndGet();
        if (query.isEmpty()) {
            results.postValue(Collections.emptyList());
            return;
        }
        services.executors().dbRead().execute(() -> {
            List<WordItem> found;
            switch (selected) {
                case FAVORITES:
                    found = services.deckService().searchFavorites(query);
                    break;
                case NOTEBOOK:
                    found = services.deckService().listNotebookWords(query);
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
}
