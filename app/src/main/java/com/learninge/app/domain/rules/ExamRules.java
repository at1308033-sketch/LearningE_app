package com.learninge.app.domain.rules;

import java.util.List;

/**
 * Tính giờ và chấm điểm thi thử. Java thuần.
 */
public final class ExamRules {

    private ExamRules() {
    }

    /**
     * Điểm 0..100, làm tròn; câu chưa làm tính sai.
     */
    public static int score(int correct, int total) {
        return total == 0 ? 0 : (int) Math.round(correct * 100.0 / total);
    }

    /**
     * Câu mở ra khi làm tiếp: câu đầu tiên chưa chọn; làm hết rồi thì câu cuối để nộp.
     *
     * @param selected đáp án đã chọn theo thứ tự câu, null = chưa chọn
     */
    public static int resumeIndex(List<Integer> selected) {
        for (int i = 0; i < selected.size(); i++) {
            if (selected.get(i) == null) {
                return i;
            }
        }
        return Math.max(0, selected.size() - 1);
    }

    /**
     * Mili giây còn lại, tính từ lúc bắt đầu nên tắt app không dừng đồng hồ.
     */
    public static long remainingMillis(long startedAt, int durationSec, long now) {
        return Math.max(0, startedAt + durationSec * 1_000L - now);
    }

    /**
     * Thời gian đã làm, không vượt thời lượng của đề.
     */
    public static int usedSeconds(long startedAt, int durationSec, long now) {
        return (int) Math.max(0, Math.min(durationSec, (now - startedAt) / 1_000));
    }
}
