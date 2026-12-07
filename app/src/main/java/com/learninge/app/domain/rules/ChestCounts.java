package com.learninge.app.domain.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Quy tắc đếm số thẻ trong 5 rương Leitner (hộp 1..5) và chênh lệch sau phiên. Java thuần.
 */
public final class ChestCounts {
    public static final int BOX_COUNT = 5;

    private ChestCounts() {
    }

    public static List<Integer> empty() {
        return List.of(0, 0, 0, 0, 0);
    }

    /**
     * Chuẩn hóa bản đồ {@code box (1..5) -> count} thành danh sách đủ 5 phần tử; bỏ qua hộp ngoài phạm vi và số âm.
     */
    public static List<Integer> fromBoxMap(Map<Integer, Integer> byBox) {
        if (byBox == null || byBox.isEmpty()) {
            return empty();
        }
        List<Integer> counts = new ArrayList<>(BOX_COUNT);
        for (int box = 1; box <= BOX_COUNT; box++) {
            Integer raw = byBox.get(box);
            counts.add(raw == null ? 0 : Math.max(0, raw));
        }
        return Collections.unmodifiableList(counts);
    }

    /**
     * Đảm bảo danh sách luôn có đúng 5 phần tử không âm.
     */
    public static List<Integer> normalize(List<Integer> counts) {
        if (counts == null || counts.isEmpty()) {
            return empty();
        }
        List<Integer> result = new ArrayList<>(BOX_COUNT);
        for (int i = 0; i < BOX_COUNT; i++) {
            Integer raw = i < counts.size() ? counts.get(i) : Integer.valueOf(0);
            result.add(raw == null ? 0 : Math.max(0, raw));
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Tổng số thẻ trên cả 5 rương.
     */
    public static int total(List<Integer> counts) {
        List<Integer> normalized = normalize(counts);
        int sum = 0;
        for (int count : normalized) {
            sum += count;
        }
        return sum;
    }

    /**
     * Số thẻ đã thành thạo (nằm ở hộp 5).
     */
    public static int mastered(List<Integer> counts) {
        return normalize(counts).get(BOX_COUNT - 1);
    }

    /**
     * Số thẻ đang học (nằm ở hộp 1..4).
     */
    public static int learning(List<Integer> counts) {
        return total(counts) - mastered(counts);
    }

    /**
     * Chênh lệch từng rương từ {@code before} sang {@code after}.
     */
    public static List<Integer> deltas(List<Integer> before, List<Integer> after) {
        List<Integer> b = normalize(before);
        List<Integer> a = normalize(after);
        List<Integer> diff = new ArrayList<>(BOX_COUNT);
        for (int i = 0; i < BOX_COUNT; i++) {
            diff.add(a.get(i) - b.get(i));
        }
        return Collections.unmodifiableList(diff);
    }

    /**
     * Định dạng chênh lệch hiển thị trên nhãn rương (dùng dấu trừ Unicode U+2212 cho số âm).
     */
    public static String formatDelta(int delta) {
        if (delta > 0) {
            return "+" + delta;
        }
        return String.valueOf(delta).replace('-', '−');
    }
}
