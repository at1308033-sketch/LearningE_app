package com.learninge.app.domain.rules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TopicStarsTest {

    @Test
    public void stars_zeroOrNegativeTotal_returnsZero() {
        assertEquals(0, TopicStars.stars(0, 0));
        assertEquals(0, TopicStars.stars(5, 0));
        assertEquals(0, TopicStars.stars(3, -1));
    }

    @Test
    public void stars_boundariesForTwenty() {
        int[][] expected = {
                {-1, 0},
                {0, 0},
                {6, 0},   // 3*6=18 < 20
                {7, 1},   // 3*7=21 >= 20
                {13, 1},  // 3*13=39 < 40
                {14, 2},  // 3*14=42 >= 40
                {19, 2},
                {20, 3},
                {25, 3}
        };
        for (int[] pair : expected) {
            assertEquals("mastered=" + pair[0], pair[1], TopicStars.stars(pair[0], 20));
        }
    }

    @Test
    public void isUnlocked_levelMatrix() {
        // User A1
        assertTrue(TopicStars.isUnlocked("A1", "A1"));
        assertFalse(TopicStars.isUnlocked("A2", "A1"));
        assertFalse(TopicStars.isUnlocked("B1", "A1"));

        // User A2
        assertTrue(TopicStars.isUnlocked("A1", "A2"));
        assertTrue(TopicStars.isUnlocked("A2", "A2"));
        assertFalse(TopicStars.isUnlocked("B1", "A2"));

        // User B1
        assertTrue(TopicStars.isUnlocked("A1", "B1"));
        assertTrue(TopicStars.isUnlocked("A2", "B1"));
        assertTrue(TopicStars.isUnlocked("B1", "B1"));
    }

    @Test
    public void isUnlocked_nullAndUnknownDefaults() {
        // userLevel null/unknown -> default A1
        assertTrue(TopicStars.isUnlocked("A1", null));
        assertFalse(TopicStars.isUnlocked("A2", null));
        assertFalse(TopicStars.isUnlocked("B1", "C1"));

        // topicLevel null/unknown -> true
        assertTrue(TopicStars.isUnlocked(null, "A1"));
        assertTrue(TopicStars.isUnlocked(null, null));
        assertTrue(TopicStars.isUnlocked("UNKNOWN", "A1"));
    }
}
