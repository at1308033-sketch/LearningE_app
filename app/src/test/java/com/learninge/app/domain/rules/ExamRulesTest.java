package com.learninge.app.domain.rules;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class ExamRulesTest {

    @Test
    public void score_rounds() {
        assertEquals(80, ExamRules.score(16, 20));
        assertEquals(33, ExamRules.score(1, 3));
        assertEquals(67, ExamRules.score(2, 3));
        assertEquals(0, ExamRules.score(0, 0));
    }

    @Test
    public void remainingMillis_countsFromStart() {
        assertEquals(900_000, ExamRules.remainingMillis(1_000, 900, 1_000));
        assertEquals(1, ExamRules.remainingMillis(0, 900, 899_999));
        assertEquals(0, ExamRules.remainingMillis(0, 900, 900_000));
        assertEquals(0, ExamRules.remainingMillis(0, 900, 5_000_000));
    }

    @Test
    public void resumeIndex_newAttempt_startsAtFirstQuestion() {
        assertEquals(0, ExamRules.resumeIndex(Arrays.asList(null, null, null)));
        assertEquals(0, ExamRules.resumeIndex(List.of()));
    }

    @Test
    public void resumeIndex_opensFirstUnansweredQuestion() {
        assertEquals(2, ExamRules.resumeIndex(Arrays.asList(1, 0, null, 3, null)));
        assertEquals(0, ExamRules.resumeIndex(Arrays.asList(null, 0, 2)));
    }

    @Test
    public void resumeIndex_allAnswered_opensLastQuestionToSubmit() {
        assertEquals(2, ExamRules.resumeIndex(Arrays.asList(1, 0, 2)));
    }

    @Test
    public void usedSeconds_isCappedByDuration() {
        assertEquals(60, ExamRules.usedSeconds(0, 900, 60_500));
        assertEquals(900, ExamRules.usedSeconds(0, 900, 5_000_000));
        assertEquals(0, ExamRules.usedSeconds(10_000, 900, 0));
    }
}
