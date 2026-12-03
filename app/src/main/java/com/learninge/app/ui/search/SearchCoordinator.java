package com.learninge.app.ui.search;

import java.util.Objects;

/**
 * Điều phối tìm kiếm SCR-18: gõ phím debounce 250 ms, đổi chip thì tìm ngay.
 * Logic thuần Java để test được không cần Android.
 */
final class SearchCoordinator {
    /**
     * Thời gian chờ sau lần gõ cuối trước khi tìm (UI-UX-SPECIFICATION SCR-18).
     */
    static final long DEBOUNCE_MS = 250;

    /**
     * Bộ đặt lịch (android.os.Handler ở production, giả lập trong test).
     */
    interface Scheduler {
        void postDelayed(Runnable task, long delayMillis);

        void remove(Runnable task);
    }

    /**
     * Nhận yêu cầu tìm sau khi đã gộp/huỷ.
     */
    interface Sink {
        void search(SearchFilter filter, String query);
    }

    private final Scheduler scheduler;
    private final Sink sink;
    private final Runnable pending = this::dispatch;
    private SearchFilter filter = SearchFilter.RESULTS;
    private String query = "";

    SearchCoordinator(Scheduler scheduler, Sink sink) {
        this.scheduler = scheduler;
        this.sink = sink;
    }

    /**
     * Gõ phím: luôn debounce lại từ đầu.
     */
    void onQueryChanged(String newQuery) {
        query = newQuery == null ? "" : newQuery;
        scheduler.remove(pending);
        scheduler.postDelayed(pending, DEBOUNCE_MS);
    }

    /**
     * Đổi chip: huỷ debounce và tìm ngay với từ khoá hiện tại.
     */
    void onFilterChanged(SearchFilter newFilter) {
        filter = Objects.requireNonNull(newFilter);
        scheduler.remove(pending);
        dispatch();
    }

    /**
     * Huỷ callback đang chờ khi ViewModel bị xoá.
     */
    void clear() {
        scheduler.remove(pending);
    }

    SearchFilter filter() {
        return filter;
    }

    String query() {
        return query;
    }

    private void dispatch() {
        sink.search(filter, query);
    }
}
