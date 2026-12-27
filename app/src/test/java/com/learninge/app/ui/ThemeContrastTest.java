package com.learninge.app.ui;

import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import javax.xml.parsers.DocumentBuilderFactory;

/**
 * Kiểm tra độ tương phản của chữ và đường viền ở giao diện sáng và tối theo WCAG.
 */
public class ThemeContrastTest {
    private final List<String> failures = new ArrayList<>();
    private Map<String, String> colors;
    private Map<String, String> night;

    @Before
    public void loadColors() throws Exception {
        Path res = Path.of("src/main/res");
        if (!Files.isRegularFile(res.resolve("values/colors.xml"))) {
            res = Path.of("app/src/main/res");
        }
        colors = readColors(res.resolve("values/colors.xml"));
        Path overrides = res.resolve("values-night/colors.xml");
        night = Files.exists(overrides) ? readColors(overrides) : Map.of();
    }

    @Test
    public void nightColorsExistInLightPalette() {
        Set<String> missing = new TreeSet<>(night.keySet());
        missing.removeAll(colors.keySet());
        assertTrue("Missing from values/colors.xml: " + missing, missing.isEmpty());
    }

    @Test
    public void lightPaletteMeetsContrastRequirements() {
        // button_white_text dùng colorPrimary trong fragment_home, fragment_word_list và fragment_deck_detail.
        text("primary", "on_hero");
        text("feat_learn", "on_hero");
        text("feat_deck", "on_hero");
        checkContrast("Light");
    }

    @Test
    public void darkPaletteMeetsContrastRequirements() {
        colors.putAll(night);
        text("on_sun", "on_hero"); // color-night/button_white_text đổi màu chữ trên các nút trắng.
        checkContrast("Dark");
    }

    private void checkContrast(String palette) {
        text("on_surface", "background", "surface", "surface_variant");
        text("on_surface_variant", "background", "surface");
        text("primary", "surface");
        text("on_primary", "primary", "success", "error", "level_a1", "level_a2", "level_b1");
        text("on_primary_container", "primary_container");
        text("success", "surface", "success_container");
        text("error", "surface", "error_container");
        for (String feature : List.of("learn", "quiz", "exam", "deck", "streak")) {
            String color = "feat_" + feature;
            text(color, "surface", color + "_container");
            text("on_" + color, color);
            text("on_primary", color);
        }
        for (String edge : List.of("_start", "_end")) {
            for (String hero : List.of("brand", "learn", "quiz", "exam", "deck")) {
                text("on_hero", "hero_" + hero + edge);
            }
            text("on_sun", "hero_streak" + edge);
            // Phụ đề trong fragment_login, fragment_word_list, fragment_quiz_result và fragment_exam_hub.
            text("on_hero_variant", "hero_brand" + edge, "hero_learn" + edge,
                    "hero_quiz" + edge, "hero_exam" + edge);
            // Nhãn trong fragment_deck_detail và đồng hồ trong fragment_leaderboard dùng bg_hero_chip
            // (hero_track bán trong suốt) nên phải trộn với dải nền phía sau trước khi đo.
            overlay("deck_chip", "hero_track", "hero_deck" + edge);
            overlay("streak_chip", "hero_track", "hero_streak" + edge);
            text("on_hero", "deck_chip");
            text("on_sun", "streak_chip");
        }

        text("on_sun", "feat_streak_decor"); // Số ngày trong fragment_home, điểm XP trong fragment_session_result.
        text("primary", "primary_container"); // Ảnh đại diện bằng chữ trong fragment_me.
        text("primary", "background"); // Nút khách trong fragment_login.
        text("feat_learn", "background"); // Nút tiếp tục trong fragment_session_result.
        // Nhãn nổi khi nhập trong fragment_quiz và fragment_deck_edit, lỗi từ QuizFragment.
        text("feat_quiz", "background");
        text("feat_deck", "background");
        text("error", "background");
        text("on_surface_variant", "surface_variant"); // ChestRowView khi số thẻ giảm.
        text("on_surface_variant", "disabled_background"); // button_text và button_background khi nút bị khóa.
        text("on_feat_streak", "feat_learn"); // Nút ôn trong view_progress_game dùng review_button.

        // RankAdapter tô nền dòng của mình trong item_rank, giữ màu tên và thứ hạng.
        text("on_surface", "primary_container");
        text("on_surface_variant", "primary_container");
        // QuizFragment đổi nền đáp án (item_option) và ví dụ phản hồi (fragment_quiz).
        text("on_surface", "success_container", "error_container");
        text("on_surface_variant", "success_container", "error_container");
        text("on_surface", "feat_exam_container"); // Ô đã trả lời trong QuestionGridSheet.
        text("on_surface", "feat_learn_container"); // Từ vựng trong fragment_word_detail.
        // Tiêu đề và phụ đề trong fragment_import, tiêu đề và giới hạn XP trong fragment_session_result.
        text("on_surface", "feat_deck_container", "feat_streak_container");
        text("on_surface_variant", "feat_deck_container", "feat_streak_container");

        check("outline_strong", "surface", 3.0);
        check("outline_strong", "background", 3.0);
        assertTrue(palette + " contrast failures:\n" + String.join("\n", failures), failures.isEmpty());
    }

    private void overlay(String result, String top, String bottom) {
        int over = Integer.parseUnsignedInt(colors.get(top).substring(1), 16);
        int under = Integer.parseUnsignedInt(colors.get(bottom).substring(1), 16);
        double alpha = (over >>> 24) / 255.0;
        int mixed = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            mixed = mixed << 8 | (int) Math.round((over >>> shift & 0xff) * alpha + (under >>> shift & 0xff) * (1 - alpha));
        }
        colors.put(result, String.format(Locale.ROOT, "#%06X", mixed));
    }

    private void text(String foreground, String... backgrounds) {
        for (String background : backgrounds) {
            check(foreground, background, 4.5);
        }
    }

    private void check(String foreground, String background, double minimum) {
        String pair = foreground + "/" + background;
        Integer fg = opaqueColor(foreground, pair);
        Integer bg = opaqueColor(background, pair);
        if (fg == null || bg == null) {
            return;
        }
        double a = luminance(fg);
        double b = luminance(bg);
        double ratio = (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
        if (ratio < minimum) {
            failures.add(String.format(Locale.ROOT, "%s %.2f:1 (minimum %.1f:1)", pair, ratio, minimum));
        }
    }

    private Integer opaqueColor(String name, String pair) {
        String value = colors.get(name);
        if (value == null) {
            failures.add(pair + ": missing " + name);
        } else if (!value.matches("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) {
            failures.add(pair + ": invalid " + name + " = " + value);
        } else {
            int color = Integer.parseUnsignedInt(value.substring(1), 16);
            if (value.length() == 7 || (color >>> 24) == 255) {
                return color;
            }
            failures.add(pair + ": non-opaque " + name + " = " + value);
        }
        return null;
    }

    private static double luminance(int color) {
        return 0.2126 * linear(color >>> 16) + 0.7152 * linear(color >>> 8) + 0.0722 * linear(color);
    }

    private static double linear(int channel) {
        double c = (channel & 0xff) / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static Map<String, String> readColors(Path file) throws Exception {
        NodeList nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(file.toFile()).getElementsByTagName("color");
        Map<String, String> result = new HashMap<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Element color = (Element) nodes.item(i);
            result.put(color.getAttribute("name"), color.getTextContent().trim());
        }
        return result;
    }
}
