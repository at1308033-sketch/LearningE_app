package com.learninge.app.ui.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class SearchCoordinatorTest {

    @Test
    public void typing_waitsDebounceBeforeSearching() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> calls = new ArrayList<>();
        SearchCoordinator coordinator = new SearchCoordinator(scheduler,
                (filter, query) -> calls.add(filter + ":" + query));

        coordinator.onQueryChanged("cat");

        assertTrue(calls.isEmpty());
        assertEquals(List.of(SearchCoordinator.DEBOUNCE_MS), scheduler.delays);
        scheduler.fire();
        assertEquals(List.of("RESULTS:cat"), calls);
    }

    @Test
    public void secondKeystroke_cancelsPreviousPendingSearch() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> calls = new ArrayList<>();
        SearchCoordinator coordinator = new SearchCoordinator(scheduler,
                (filter, query) -> calls.add(filter + ":" + query));

        coordinator.onQueryChanged("c");
        coordinator.onQueryChanged("ca");
        scheduler.fire();

        assertEquals(List.of("RESULTS:ca"), calls);
        assertNull(scheduler.scheduled);
    }

    @Test
    public void changingFilter_searchesImmediatelyWithoutDebounce() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> calls = new ArrayList<>();
        SearchCoordinator coordinator = new SearchCoordinator(scheduler,
                (filter, query) -> calls.add(filter + ":" + query));

        coordinator.onQueryChanged("cat");
        coordinator.onFilterChanged(SearchFilter.FAVORITES);

        assertEquals(List.of("FAVORITES:cat"), calls);
        assertEquals(SearchFilter.FAVORITES, coordinator.filter());
        scheduler.fire();
        assertEquals(List.of("FAVORITES:cat"), calls);
    }

    @Test
    public void clear_cancelsPendingSearch() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> calls = new ArrayList<>();
        SearchCoordinator coordinator = new SearchCoordinator(scheduler,
                (filter, query) -> calls.add(filter + ":" + query));

        coordinator.onQueryChanged("cat");
        coordinator.clear();
        scheduler.fire();

        assertTrue(calls.isEmpty());
    }

    @Test
    public void nullQuery_becomesEmptyString() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> calls = new ArrayList<>();
        SearchCoordinator coordinator = new SearchCoordinator(scheduler,
                (filter, query) -> calls.add(filter + ":" + query));

        coordinator.onQueryChanged(null);
        coordinator.onFilterChanged(SearchFilter.NOTEBOOK);

        assertEquals(List.of("NOTEBOOK:"), calls);
    }

    private static final class FakeScheduler implements SearchCoordinator.Scheduler {
        private final List<Long> delays = new ArrayList<>();
        private Runnable scheduled;

        @Override
        public void postDelayed(Runnable task, long delayMillis) {
            scheduled = task;
            delays.add(delayMillis);
        }

        @Override
        public void remove(Runnable task) {
            if (scheduled == task) {
                scheduled = null;
            }
        }

        void fire() {
            Runnable task = scheduled;
            scheduled = null;
            if (task != null) {
                task.run();
            }
        }
    }
}
