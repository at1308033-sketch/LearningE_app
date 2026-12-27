package com.learninge.app.domain.rules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDateTime;
import java.time.LocalTime;

public class ReminderRulesTest {

    private static final LocalDateTime TARGET = LocalDateTime.of(2026, 12, 31, 8, 0);
    private static final LocalTime AT = TARGET.toLocalTime();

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
    public void restoreTrigger_keepsPendingAlarmDuringWindowAndDoze() {
        assertEquals(TARGET, ReminderRules.restoreTrigger(TARGET, AT, TARGET));
        assertEquals(TARGET, ReminderRules.restoreTrigger(TARGET.plusMinutes(3), AT, TARGET));
        assertEquals(TARGET, ReminderRules.restoreTrigger(TARGET.plusMinutes(10), AT, TARGET));
        assertEquals(TARGET, ReminderRules.restoreTrigger(TARGET.plusHours(4), AT, TARGET));
    }

    @Test
    public void restoreTrigger_keepsWindowAcrossMidnight() {
        LocalDateTime late = TARGET.withHour(23).withMinute(58);
        assertEquals(late, ReminderRules.restoreTrigger(late.plusMinutes(5), late.toLocalTime(), late));
        assertEquals(late, ReminderRules.restoreTrigger(late.plusMinutes(10), late.toLocalTime(), late));
        assertEquals(late.plusDays(1), ReminderRules.restoreTrigger(late.plusMinutes(11), late.toLocalTime(), late));
    }

    @Test
    public void restoreTrigger_newOrChangedTimeUsesNextFutureOccurrence() {
        LocalDateTime now = TARGET.plusMinutes(3);
        assertEquals(TARGET.plusDays(1), ReminderRules.restoreTrigger(now, AT, null));
        assertEquals(TARGET.plusHours(1), ReminderRules.restoreTrigger(now, AT.plusHours(1), TARGET));
    }

    @Test
    public void restoreTrigger_afterSeveralDaysDoesNotReplayPastDays() {
        assertEquals(TARGET, ReminderRules.restoreTrigger(TARGET.minusHours(1), AT, TARGET.minusDays(3)));
    }

    @Test
    public void afterAlarm_earlyOnTimeOrLate_advancesOnceEvenAfterRestore() {
        for (int seconds : new int[]{-30, 0, 180, 600, 4 * 3600}) {
            LocalDateTime now = TARGET.plusSeconds(seconds);
            ReminderRules.Delivery delivery = ReminderRules.afterAlarm(now, AT, TARGET);
            assertTrue(delivery.due());
            assertEquals(TARGET.plusDays(1), delivery.next());
            assertEquals(TARGET.plusDays(1), ReminderRules.restoreTrigger(now, AT, delivery.next()));
        }
    }

    @Test
    public void afterAlarm_duplicateDeliveryDoesNotSkipTomorrow() {
        LocalDateTime now = TARGET.plusMinutes(3);
        ReminderRules.Delivery duplicate = ReminderRules.afterAlarm(now, AT, TARGET.plusDays(1));
        assertFalse(duplicate.due());
        assertEquals(TARGET.plusDays(1), duplicate.next());
    }

    @Test
    public void afterAlarm_earlyBeforeMidnight_keepsTomorrow() {
        LocalDateTime midnight = TARGET.plusDays(1).withHour(0);
        ReminderRules.Delivery early = ReminderRules.afterAlarm(midnight.minusSeconds(15), LocalTime.MIDNIGHT,
                midnight);
        assertFalse(early.due());
        assertEquals(midnight, early.next());
    }

    @Test
    public void afterAlarm_lateAcrossMidnight_stillNotifiesTonight() {
        LocalDateTime late = TARGET.withHour(23).withMinute(58);
        LocalDateTime now = late.plusMinutes(5);
        ReminderRules.Delivery morning = ReminderRules.afterAlarm(now, late.toLocalTime(), late);
        assertTrue(morning.due());
        assertEquals(late.plusDays(1), morning.next());

        ReminderRules.Delivery evening = ReminderRules.afterAlarm(morning.next(), late.toLocalTime(),
                morning.next());
        assertTrue(evening.due());
        assertEquals(late.plusDays(2), evening.next());
    }

    @Test
    public void afterAlarm_timeChangedAfterTodaysReminder_notifiesAgainToday() {
        LocalDateTime tomorrow = ReminderRules.afterAlarm(TARGET, AT, TARGET).next();
        LocalTime evening = LocalTime.of(20, 0);
        LocalDateTime tonight = ReminderRules.restoreTrigger(TARGET.plusHours(1), evening, tomorrow);
        assertEquals(TARGET.withHour(20), tonight);
        assertTrue(ReminderRules.afterAlarm(tonight, evening, tonight).due());
    }

    @Test
    public void afterAlarm_delayedPastAnotherTarget_usesNextFutureDay() {
        LocalDateTime now = TARGET.plusDays(1).plusHours(2);
        assertEquals(TARGET.plusDays(2), ReminderRules.afterAlarm(now, AT, TARGET).next());
    }

    @Test
    public void parseTime_invalidFallsBackToEight() {
        assertEquals(LocalTime.of(21, 15), ReminderRules.parseTime("21:15"));
        assertEquals(LocalTime.of(8, 0), ReminderRules.parseTime("abc"));
        assertEquals(LocalTime.of(8, 0), ReminderRules.parseTime("25:00"));
    }
}
