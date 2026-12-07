package com.learninge.app.domain.rules;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChestCountsTest {

    @Test
    public void fromBoxMap_normalizesAndIgnoresInvalidBoxes() {
        Map<Integer, Integer> raw = new HashMap<>();
        raw.put(0, 9);
        raw.put(1, 4);
        raw.put(3, -2);
        raw.put(5, 7);
        raw.put(6, 5);
        raw.put(2, null);

        List<Integer> counts = ChestCounts.fromBoxMap(raw);
        assertEquals(List.of(4, 0, 0, 0, 7), counts);
        assertEquals(11, ChestCounts.total(counts));
        assertEquals(7, ChestCounts.mastered(counts));
        assertEquals(4, ChestCounts.learning(counts));
        assertEquals(ChestCounts.total(counts), ChestCounts.mastered(counts) + ChestCounts.learning(counts));
    }

    @Test
    public void normalize_handlesNullShortLongAndNegatives() {
        assertEquals(List.of(0, 0, 0, 0, 0), ChestCounts.normalize(null));
        assertEquals(List.of(0, 0, 0, 0, 0), ChestCounts.normalize(List.of()));
        assertEquals(List.of(2, 0, 3, 0, 0), ChestCounts.normalize(Arrays.asList(2, -5, 3)));
        assertEquals(List.of(1, 2, 0, 4, 5), ChestCounts.normalize(Arrays.asList(1, 2, null, 4, 5, 99)));
    }

    @Test
    public void deltas_computesPerBoxChangeAndTotalInvariant() {
        List<Integer> before = List.of(5, 3, 2, 1, 0);
        List<Integer> after = List.of(3, 5, 2, 2, 1);

        List<Integer> diff = ChestCounts.deltas(before, after);
        assertEquals(List.of(-2, 2, 0, 1, 1), diff);
        int deltaSum = diff.stream().mapToInt(Integer::intValue).sum();
        assertEquals(ChestCounts.total(after) - ChestCounts.total(before), deltaSum);
    }

    @Test
    public void formatDelta_formatsPositiveZeroAndNegative() {
        assertEquals("+3", ChestCounts.formatDelta(3));
        assertEquals("0", ChestCounts.formatDelta(0));
        assertEquals("−2", ChestCounts.formatDelta(-2));
    }
}
