package com.learninge.app.data.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.learninge.app.data.io.SeedContent.SeedDeck;
import com.learninge.app.data.io.SeedContent.SeedExam;
import com.learninge.app.data.io.SeedContent.SeedQuestion;
import com.learninge.app.data.io.SeedContent.SeedWord;

import org.json.JSONArray;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Kiểm tra bộ từ TOEIC và các đề thi thử đọc từ file seed thật trong assets (SCR-30..32): mã, thẻ kỳ thi, số câu,
 * đúng 4 đáp án, correct_index hợp lệ và giải thích có nội dung.
 */
public class SeedParserExamTest {
    private static final File SEED = new File("src/main/assets/seed");
    private static final int OPTION_COUNT = 4;
    private static final int QUESTION_COUNT = 30;
    private static final int DURATION_SEC = 1200;
    private static final int TOEIC_WORDS = 30;

    @Test
    public void toeicDeck_hasCodeTagAndEnoughWords() throws Exception {
        SeedDeck deck = SeedParser.deck(read(new File(SEED, "decks/X01.json")));
        assertEquals("X01", deck.code());
        assertEquals("TOEIC", deck.examTag());
        assertEquals("en", deck.language());
        assertTrue("level " + deck.level(), Set.of("A2", "B1").contains(deck.level()));
        assertTrue("words " + deck.words().size(), deck.words().size() >= TOEIC_WORDS);
        assertFalse(deck.source().isBlank());

        Set<String> uids = new HashSet<>();
        Set<String> terms = new HashSet<>();
        for (SeedWord word : deck.words()) {
            assertTrue(word.uid(), word.uid().matches("X01-[0-9]{4}"));
            assertTrue("trùng uid " + word.uid(), uids.add(word.uid()));
            assertTrue("trùng từ " + word.term(), terms.add(word.term().toLowerCase()));
            for (String field : List.of(word.term(), word.reading(), word.partOfSpeech(), word.meaning(),
                    word.example(), word.exampleTranslation())) {
                assertTrue(word.uid() + " thiếu trường", field != null && !field.isBlank());
            }
            assertTrue(word.uid() + " IPA", word.reading().matches("/.+/"));
        }
    }

    @Test
    public void exams_haveToeicAndIeltsThirtyQuestions() throws Exception {
        List<SeedExam> exams = SeedParser.exams(read(new File(SEED, "exams.json")));
        assertEquals("2 đề", 2, exams.size());

        Set<String> tags = exams.stream().map(SeedExam::examTag).collect(Collectors.toSet());
        assertEquals(Set.of("TOEIC", "IELTS"), tags);
        assertTrue("Aptis chỉ có bộ từ, không có đề",
                exams.stream().noneMatch(exam -> "APTIS".equals(exam.examTag())));

        Set<String> codes = new HashSet<>();
        for (SeedExam exam : exams) {
            assertTrue(exam.code(), exam.code().matches("E[0-9]{2}"));
            assertTrue("trùng mã " + exam.code(), codes.add(exam.code()));
            assertEquals(DURATION_SEC, exam.durationSec());
            assertFalse(exam.title().isBlank());
            assertEquals(exam.code() + " số câu", QUESTION_COUNT, exam.questions().size());
            assertQuestionNumbers(exam);
            for (SeedQuestion question : exam.questions()) {
                JSONArray options = new JSONArray(question.optionsJson());
                assertEquals(exam.code() + " câu " + question.number() + " số đáp án", OPTION_COUNT,
                        options.length());
                assertTrue(exam.code() + " câu " + question.number() + " correct_index",
                        question.correctIndex() >= 0 && question.correctIndex() < OPTION_COUNT);
                assertFalse(exam.code() + " câu " + question.number() + " thiếu câu hỏi",
                        question.question().isBlank());
                assertFalse(exam.code() + " câu " + question.number() + " thiếu giải thích",
                        question.explanation() == null || question.explanation().isBlank());
                Set<String> seen = new HashSet<>();
                for (int i = 0; i < options.length(); i++) {
                    String option = options.optString(i);
                    assertFalse(exam.code() + " câu " + question.number() + " đáp án rỗng", option.isBlank());
                    assertTrue(exam.code() + " câu " + question.number() + " đáp án trùng " + option,
                            seen.add(option));
                }
            }
        }
    }

    /**
     * Bản debug không được để file seed mẫu trùng đường dẫn đè nội dung chính thức ở main (QA T-202 phát hiện).
     */
    @Test
    public void debugSeed_doesNotShadowOfficialExamContent() throws Exception {
        assertSameIfPresent(new File("src/debug/assets/seed/exams.json"), new File(SEED, "exams.json"));
        assertSameIfPresent(new File("src/debug/assets/seed/decks/X01.json"), new File(SEED, "decks/X01.json"));
    }

    private static void assertSameIfPresent(File debugFile, File mainFile) throws Exception {
        if (!debugFile.exists()) {
            return;
        }
        assertEquals(debugFile + " phải giống bản main, nếu không bản debug sẽ đè nội dung chính thức",
                read(mainFile), read(debugFile));
    }

    private static void assertQuestionNumbers(SeedExam exam) {
        List<Integer> numbers = exam.questions().stream().map(SeedQuestion::number).collect(Collectors.toList());
        List<Integer> expected = new ArrayList<>();
        for (int number = 1; number <= QUESTION_COUNT; number++) {
            expected.add(number);
        }
        assertEquals(exam.code() + " số câu phải là 1.." + QUESTION_COUNT, expected, numbers);
    }

    private static String read(File file) throws Exception {
        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        assertFalse(file + " có BOM", text.startsWith("\uFEFF"));
        return text;
    }
}
