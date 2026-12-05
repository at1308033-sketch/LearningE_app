package com.learninge.app.data.model;

import java.util.List;

/**
 * Kết quả một phiên học thẻ (màn Kết quả phiên).
 *
 * @param deckId      bộ vừa học, -1 với phiên ôn tập
 * @param boxesBefore số thẻ ở hộp 1..5 trước phiên
 * @param reviewed    số thẻ ôn tập trong phiên vừa ôn vừa học từ mới, 0 với phiên chỉ một loại
 */
public record SessionSummary(ActivityType kind, long deckId, String displayName, int remembered, int forgotten,
                             int streakBefore, int streak, XpGain xp, List<Integer> boxesBefore,
                             List<Integer> boxesAfter, int reviewed) {

    public SessionSummary withReviewed(int count) {
        return new SessionSummary(kind, deckId, displayName, remembered, forgotten, streakBefore, streak, xp,
                boxesBefore, boxesAfter, count);
    }

    public int total() {
        return remembered + forgotten;
    }

    public int percent() {
        return total() == 0 ? 0 : Math.round(remembered * 100f / total());
    }
}
