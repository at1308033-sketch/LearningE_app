package com.learninge.app.domain.rules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDateTime;
import java.time.LocalTime;

public class ReminderRulesTest {

    @Test
    public void metGoalButCardsDue_stillNotifies() {
        assertTrue(ReminderRules.shouldNotify(10, 10, 3));
    }

    @Test
    public void metGoalAndNoCardsDue_doesNotNotify() {
        assertFalse(ReminderRules.shouldNotify(12, 10, 0));
    }

    @Test
    public void belowGoal_notifies() {
        assertTrue(ReminderRules.shouldNotify(4, 10, 0));
    }

    @Test
    public void nextTrigger_laterToday() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 4, 19, 30);
        assertEquals(LocalDateTime.of(2026, 12, 4, 20, 0), ReminderRules.nextTrigger(now, LocalTime.of(20, 0)));
    }

    @Test
    public void nextTrigger_alreadyPassed_isTomorrow() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 4, 20, 5);
        assertEquals(LocalDateTime.of(2026, 12, 5, 20, 0), ReminderRules.nextTrigger(now, LocalTime.of(20, 0)));
    }

    @Test
    public void nextTrigger_exactlyNow_isTomorrow() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 31, 20, 0);
        assertEquals(LocalDateTime.of(2027, 1, 1, 20, 0), ReminderRules.nextTrigger(now, LocalTime.of(20, 0)));
    }

    @Test
    public void parseTime_invalidFallsBackToEight() {
        assertEquals(LocalTime.of(21, 15), ReminderRules.parseTime("21:15"));
        assertEquals(LocalTime.of(8, 0), ReminderRules.parseTime("abc"));
        assertEquals(LocalTime.of(8, 0), ReminderRules.parseTime("25:00"));
    }
}
