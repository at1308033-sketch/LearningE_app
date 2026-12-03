package com.learninge.app.domain.rules;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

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
}
