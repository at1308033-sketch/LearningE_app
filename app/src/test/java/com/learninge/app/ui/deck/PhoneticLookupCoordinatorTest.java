package com.learninge.app.ui.deck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PhoneticLookupCoordinatorTest {

    @Test
    public void inputGuard_rejectsInvalidTermsAndNormalizesValidTerms() {
        assertNull(PhoneticLookupCoordinator.normalizeValidTerm(null));
        assertNull(PhoneticLookupCoordinator.normalizeValidTerm(""));
        assertNull(PhoneticLookupCoordinator.normalizeValidTerm("   "));
        assertNull(PhoneticLookupCoordinator.normalizeValidTerm("ice cream"));
        assertNull(PhoneticLookupCoordinator.normalizeValidTerm("hello\tworld"));
        assertNull(PhoneticLookupCoordinator.normalizeValidTerm("a".repeat(46)));
        assertNull(PhoneticLookupCoordinator.normalizeValidTerm("cat123"));
        assertNull(PhoneticLookupCoordinator.normalizeValidTerm("cat!"));
        assertNull(PhoneticLookupCoordinator.normalizeValidTerm("mèo"));
        assertNull(PhoneticLookupCoordinator.normalizeValidTerm("-cat"));
        assertNull(PhoneticLookupCoordinator.normalizeValidTerm("cat-"));

        assertEquals("apple", PhoneticLookupCoordinator.normalizeValidTerm("  Apple  "));
        assertEquals("well-known", PhoneticLookupCoordinator.normalizeValidTerm("Well-Known"));
        assertEquals("don't", PhoneticLookupCoordinator.normalizeValidTerm("Don’t"));
        assertEquals("a".repeat(45), PhoneticLookupCoordinator.normalizeValidTerm("A".repeat(45)));
    }

    @Test
    public void rapidTyping_debouncesAndCancelsPreviousPendingLookups() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> requestedWords = new ArrayList<>();
        List<String> results = new ArrayList<>();
        PhoneticLookupCoordinator coordinator = new PhoneticLookupCoordinator(
                scheduler,
                (word, callback) -> {
                    requestedWords.add(word);
                    callback.onResult("/ˈæpəl/");
                },
                results::add);

        coordinator.onTermChanged("a");
        coordinator.onTermChanged("ap");
        coordinator.onTermChanged("app");
        coordinator.onTermChanged("appl");
        coordinator.onTermChanged("apple");

        assertTrue(requestedWords.isEmpty());
        assertEquals(5, scheduler.delays.size());
        assertEquals(Long.valueOf(PhoneticLookupCoordinator.DEBOUNCE_MS), scheduler.delays.get(4));

        scheduler.fire();

        assertEquals(List.of("apple"), requestedWords);
        assertEquals(List.of("/ˈæpəl/"), results);
    }

    @Test
    public void invalidInputAfterTyping_cancelsPendingLookup() {
        FakeScheduler scheduler = new FakeScheduler();
        List<String> requestedWords = new ArrayList<>();
        PhoneticLookupCoordinator coordinator = new PhoneticLookupCoordinator(
                scheduler,
                (word, callback) -> requestedWords.add(word),
                phonetic -> { });

        coordinator.onTermChanged("apple");
        coordinator.onTermChanged("apple pie");
        scheduler.fire();

        assertTrue(requestedWords.isEmpty());
        assertNull(scheduler.scheduled);
    }

    @Test
    public void staleRequest_lateOldResultDoesNotOverwriteLatestResult() {
        FakeScheduler scheduler = new FakeScheduler();
        Map<String, PhoneticLookupCoordinator.Callback> inFlight = new LinkedHashMap<>();
        List<String> emitted = new ArrayList<>();
        PhoneticLookupCoordinator coordinator = new PhoneticLookupCoordinator(
                scheduler,
                inFlight::put,
                emitted::add);

        coordinator.onTermChanged("cat");
        scheduler.fire();

        coordinator.onTermChanged("dog");
        scheduler.fire();

        // Lượt mới ("dog") trả kết quả trước, lượt cũ ("cat") trả muộn sau.
        inFlight.get("dog").onResult("/dɔɡ/");
        inFlight.get("cat").onResult("/kæt/");

        assertEquals(List.of("/dɔɡ/"), emitted);
    }

    @Test
    public void invalidOrDisabledState_dropsLateInFlightResult() {
        FakeScheduler scheduler = new FakeScheduler();
        Map<String, PhoneticLookupCoordinator.Callback> inFlight = new LinkedHashMap<>();
        List<String> emitted = new ArrayList<>();
        PhoneticLookupCoordinator coordinator = new PhoneticLookupCoordinator(
                scheduler,
                inFlight::put,
                emitted::add);

        coordinator.onTermChanged("cat");
        scheduler.fire();

        // Người dùng gõ khoảng trắng làm huỷ hiệu lực token cũ trước khi kết quả cũ về.
        coordinator.onTermChanged(" ");
        inFlight.get("cat").onResult("/kæt/");
        assertTrue(emitted.isEmpty());

        coordinator.onTermChanged("dog");
        scheduler.fire();
        coordinator.clear();
        inFlight.get("dog").onResult("/dɔɡ/");
        assertTrue(emitted.isEmpty());
    }

    private static final class FakeScheduler implements PhoneticLookupCoordinator.Scheduler {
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
