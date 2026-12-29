package com.learninge.app.ui.learn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import com.learninge.app.data.model.Deck;
import com.learninge.app.data.model.DeckSummary;

import org.junit.Test;

import java.util.List;

public class LearnViewModelTest {

    @Test
    public void findActiveTopic_advancesPastTopicWithAllWordsLearned() {
        DeckSummary topic1 = summary(1L, "Gia đình", "A1", 20, 0, 20);
        DeckSummary topic2 = summary(2L, "Số đếm & Thời gian", "A1", 20, 0, 0);

        DeckSummary active = LearnViewModel.findActiveTopic(List.of(topic1, topic2), "A1");

        assertNotNull(active);
        assertEquals(2L, active.deck().id());
    }

    @Test
    public void findActiveTopic_prefersInProgressUnlockedTopic() {
        DeckSummary topic1 = summary(1L, "Gia đình", "A1", 20, 0, 0);
        DeckSummary topic2 = summary(2L, "Số đếm & Thời gian", "A1", 20, 0, 7);

        DeckSummary active = LearnViewModel.findActiveTopic(List.of(topic1, topic2), "A1");

        assertNotNull(active);
        assertEquals(2L, active.deck().id());
    }

    private static DeckSummary summary(long id, String name, String level, int total, int mastered, int learning) {
        Deck deck = new Deck(id, "uuid-" + id, "T0" + id, null, name, null, "en", level, null, null, false, 0L);
        return new DeckSummary(deck, total, mastered, learning, 0);
    }
}
