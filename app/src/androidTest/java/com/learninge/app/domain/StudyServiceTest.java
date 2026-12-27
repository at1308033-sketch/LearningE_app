package com.learninge.app.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.learninge.app.TestApp;
import com.learninge.app.core.ErrorCode;
import com.learninge.app.data.model.ActivityType;
import com.learninge.app.data.model.SessionSummary;
import com.learninge.app.data.model.TodaySession;
import com.learninge.app.data.model.TodaySummary;
import com.learninge.app.data.model.WordDetail;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.stream.Collectors;

@RunWith(AndroidJUnit4.class)
public class StudyServiceTest {
    private TestApp app;
    private StudyService service;

    @Before
    public void open() {
        app = new TestApp();
        service = app.services.studyService();
        app.deck(1, "T01", null, "A1");
        for (int i = 0; i < 12; i++) {
            app.word(10 + i, 1, "word" + i);
        }
    }

    @After
    public void close() {
        app.close();
    }

    @Test
    public void newSession_takesRemainingGoal() {
        assertEquals(10, service.newSession(1).value.size());
        for (int i = 0; i < 8; i++) {
            service.rate(10 + i, true);
        }
        // Mục tiêu còn 2 nhưng phiên tối thiểu 5, bộ chỉ còn 4 từ mới.
        assertEquals(4, service.newSession(1).value.size());
    }

    @Test
    public void todaySession_putsDueCardsFirstThenNewWordsOfDeck() {
        app.deck(2, "T02", null, "A1");
        app.word(100, 2, "due");
        app.progress(100, 1, TestApp.TODAY);
        TodaySession today = service.todaySession(1).value;
        assertEquals(List.of(100L), ids(today.due()));
        assertEquals(10, today.fresh().size());
        assertTrue(ids(today.fresh()).stream().allMatch(id -> id >= 10 && id < 22));
    }

    @Test
    public void todaySession_hasTheCardsHomePromised() {
        app.deck(2, "T02", null, "A1");
        app.word(100, 2, "due");
        app.progress(100, 1, TestApp.TODAY);
        app.sql("UPDATE card_progress SET review_count = 1");
        service.rate(10, true);
        TodaySummary home = app.services.progressService().today().value;
        TodaySession session = service.todaySession(home.lastDeck().deck().id()).value;
        assertEquals(1, home.due());
        assertEquals(9, home.newWords());
        assertEquals(home.due(), session.due().size());
        assertEquals(home.newWords(), session.fresh().size());
    }

    @Test
    public void todaySession_whenDeckRunsOut_continuesWithNextUnlockedTopic() {
        // T01 còn 2 từ mới; T02 (A1) đứng sau; T03 (B1) chưa mở khóa.
        for (int i = 0; i < 10; i++) {
            app.progress(10 + i, 2, "2026-11-20");
        }
        app.deck(2, "T02", null, "A1");
        app.deck(3, "T03", null, "B1");
        for (int i = 0; i < 12; i++) {
            app.word(40 + i, 3, "locked" + i);
            app.word(60 + i, 2, "next" + i);
        }
        TodaySummary home = app.services.progressService().today().value;
        TodaySession session = service.todaySession(1).value;
        assertEquals(10, home.newWords());
        assertEquals(home.newWords(), session.fresh().size());
        assertEquals(List.of(20L, 21L), ids(session.fresh()).subList(0, 2));
        assertTrue(ids(session.fresh()).subList(2, 10).stream().allMatch(id -> id >= 60 && id < 72));
        // Chủ đề vừa mở chỉ còn 1 từ: con số Trang chủ không đổi vì phần thiếu lấy từ T02.
        service.rate(20, true);
        assertEquals(9, app.services.progressService().today().value.newWords());
        assertEquals(9, service.todayNewWords(1).value.size());
    }

    @Test
    public void deckReviewSession_takesDueCardsOfDeckElseAllLearned() {
        app.deck(2, "T02", null, "A1");
        app.word(100, 2, "otherDeck");
        app.progress(100, 1, TestApp.TODAY);
        app.progress(10, 3, "2026-11-20");
        app.progress(11, 1, "2026-11-12");
        assertEquals("chưa có thẻ đến hạn: ôn mọi thẻ đã học, hộp thấp trước", List.of(11L, 10L),
                ids(service.deckReviewSession(1).value));
        app.progress(12, 2, TestApp.TODAY);
        assertEquals(List.of(12L), ids(service.deckReviewSession(1).value));
        assertEquals(ErrorCode.NOTHING_TO_STUDY, service.deckReviewSession(3).error);
    }

    @Test
    public void rateExtraReview_keepsScheduleOfNotDueCardWhenRemembered() {
        app.progress(10, 3, "2026-11-20");
        assertEquals(3, (int) service.rateExtraReview(10, true).value);
        assertEquals("2026-11-20", app.text("SELECT next_review_date FROM card_progress WHERE word_id = 10"));
        assertEquals(1, (int) service.rateExtraReview(10, false).value);
    }

    @Test
    public void todaySession_withoutDeck_isOnlyDueCards() {
        app.progress(10, 1, TestApp.TODAY);
        TodaySession today = service.todaySession(StudyService.NO_DECK).value;
        assertEquals(List.of(10L), ids(today.due()));
        assertTrue(today.fresh().isEmpty());
    }

    @Test
    public void todaySession_withNothingDueAndNoDeck_isNothingToStudy() {
        assertEquals(ErrorCode.NOTHING_TO_STUDY, service.todaySession(StudyService.NO_DECK).error);
    }

    @Test
    public void finishTodaySession_recordsReviewAndLearn() {
        SessionSummary summary = service.finishTodaySession(1, 2, 10, 11, 1, 0, List.of(0, 0, 0, 0, 0)).value;
        assertEquals(ActivityType.LEARN, summary.kind());
        assertEquals(1, summary.deckId());
        assertEquals(2, summary.reviewed());
        assertEquals(12, summary.total());
        assertEquals(1, app.number("SELECT COUNT(*) FROM study_log WHERE activity_type = 'REVIEW'"));
        assertEquals(1, app.number("SELECT COUNT(*) FROM study_log WHERE activity_type = 'LEARN' "
                + "AND ref_uuid = 'T01'"));
    }

    @Test
    public void finishTodaySession_withOnlyDueCards_isReview() {
        SessionSummary summary = service.finishTodaySession(StudyService.NO_DECK, 3, 0, 3, 0, 0,
                List.of(0, 0, 0, 0, 0)).value;
        assertEquals(ActivityType.REVIEW, summary.kind());
        assertEquals(StudyService.NO_DECK, summary.deckId());
        assertEquals(0, summary.reviewed());
        assertEquals(0, app.number("SELECT COUNT(*) FROM study_log WHERE activity_type = 'LEARN'"));
    }

    @Test
    public void newSession_withoutNewWords_isNothingToStudy() {
        for (int i = 0; i < 12; i++) {
            service.rate(10 + i, false);
        }
        assertEquals(ErrorCode.NOTHING_TO_STUDY, service.newSession(1).error);
    }

    @Test
    public void rate_twice_keepsOneRowAndMovesBox() {
        assertEquals(2, (int) service.rate(10, true).value);
        assertEquals(3, (int) service.rate(10, true).value);
        assertEquals(1, app.number("SELECT COUNT(*) FROM card_progress"));
        assertEquals(2, app.number("SELECT review_count FROM card_progress"));
        assertEquals("2026-11-14", app.text("SELECT next_review_date FROM card_progress"));
        assertEquals(TestApp.TODAY, app.text("SELECT first_learned_date FROM card_progress"));
        assertEquals(1, app.number("SELECT dirty FROM card_progress"));
    }

    @Test
    public void rate_forgotten_returnsToBox1Tomorrow() {
        app.progress(10, 4, TestApp.TODAY);
        assertEquals(1, (int) service.rate(10, false).value);
        assertEquals("2026-11-11", app.text("SELECT next_review_date FROM card_progress"));
        // Ngày học lần đầu không đổi khi ôn lại.
        assertEquals("2026-11-01", app.text("SELECT first_learned_date FROM card_progress"));
    }

    @Test
    public void reviewSession_ordersByPriorityAndSkipsFuture() {
        app.progress(10, 3, "2026-11-10");
        app.progress(11, 1, "2026-11-10");
        app.progress(12, 5, "2026-11-08");
        app.progress(13, 2, "2026-11-11");
        // Điểm ReviewPriority: từ 11 = 8 (hộp 1), từ 10 = 4 (hộp 3), từ 12 = 2 (hộp 5, quá hạn 2 ngày).
        assertEquals(List.of(11L, 10L, 12L), reviewIds());

        // Từ 12 quên 3 lần thì thành 11 điểm, lên đầu.
        app.sql("UPDATE card_progress SET lapse_count = 3 WHERE word_id = 12");
        assertEquals(List.of(12L, 11L, 10L), reviewIds());
    }

    private List<Long> reviewIds() {
        return service.reviewSession().value.stream().map(card -> card.item().word().id())
                .collect(java.util.stream.Collectors.toList());
    }

    @Test
    public void reviewSession_isLimitedTo50() {
        app.deck(2, "T02", null, "A1");
        for (int i = 0; i < 60; i++) {
            app.word(100 + i, 2, "w" + i);
            app.progress(100 + i, 1, "2026-11-09");
        }
        assertEquals(50, service.reviewSession().value.size());
    }

    @Test
    public void finishSession_recordsActivityAndStreak() {
        List<Integer> before = service.boxCounts();
        service.rate(10, true);
        service.rate(11, false);
        SessionSummary summary = service.finishSession(ActivityType.LEARN, 1, 1, 1, 0, before).value;
        assertEquals(50, summary.percent());
        assertEquals(1, summary.streak());
        assertEquals(List.of(1, 1, 0, 0, 0), summary.boxesAfter());
        assertTrue(summary.displayName().startsWith("Minh"));
        assertEquals("T01", app.text("SELECT ref_uuid FROM study_log WHERE activity_type = 'LEARN'"));
    }

    private static List<Long> ids(List<WordDetail> cards) {
        return cards.stream().map(card -> card.item().word().id()).collect(Collectors.toList());
    }
}
