package com.learninge.app.domain.rules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class QuizGeneratorTest {

    private static final Random SEED_42 = new Random(42);

    private static QuizGenerator.Candidate word(long id, String term, String meaning, String example,
                                                String translation, int box, String deck, String level) {
        return new QuizGenerator.Candidate(id, term, null, meaning, example, translation, box, deck, level);
    }

    /** Pool N từ đã học, mỗi từ một chủ đề/cấp, ví dụ luôn chứa term. */
    private static List<QuizGenerator.Candidate> learnedPool(int n, int box) {
        List<QuizGenerator.Candidate> pool = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String term = "word" + i;
            pool.add(word(i + 1, term, "nghia " + i, "I use " + term + " daily.", "toi dung " + term,
                    box, "deck-a", "A1"));
        }
        return pool;
    }

    private static long countType(List<QuizGenerator.Question> questions, QuizQuestionType type) {
        long count = 0;
        for (QuizGenerator.Question question : questions) {
            if (question.type() == type) {
                count++;
            }
        }
        return count;
    }

    private static QuizGenerator.Question firstOfType(List<QuizGenerator.Question> questions,
                                                      QuizQuestionType type) {
        for (QuizGenerator.Question question : questions) {
            if (question.type() == type) {
                return question;
            }
        }
        return null;
    }

    private static Map<Long, QuizGenerator.Candidate> byId(List<QuizGenerator.Candidate> pool) {
        Map<Long, QuizGenerator.Candidate> map = new HashMap<>();
        for (QuizGenerator.Candidate candidate : pool) {
            map.put(candidate.wordId(), candidate);
        }
        return map;
    }

    @Test
    public void generate_tenQuestions_twoPerType_noWordRepeated() {
        List<QuizGenerator.Candidate> pool = learnedPool(12, 2);
        List<QuizGenerator.Question> questions =
                QuizGenerator.generate(pool, pool, 10, new Random(42));

        assertEquals(10, questions.size());
        for (QuizQuestionType type : QuizQuestionType.values()) {
            assertEquals(2, countType(questions, type));
        }
        Set<Long> ids = new HashSet<>();
        for (QuizGenerator.Question question : questions) {
            assertTrue("từ lặp khi pool đủ lớn: " + question.wordId(), ids.add(question.wordId()));
        }
    }

    @Test
    public void generate_threeLearnedWords_givesSixQuestions() {
        List<QuizGenerator.Candidate> pool = new ArrayList<>();
        pool.add(word(1, "cat", "con mèo", "The cat sleeps.", "con meo ngu", 2, "deck-a", "A1"));
        pool.add(word(2, "dog", "con chó", "The dog runs.", "con cho chay", 1, "deck-a", "A1"));
        pool.add(word(3, "bird", "con chim", "The bird sings.", "con chim hot", 4, "deck-a", "A1"));
        pool.add(word(4, "fish", "con cá", "The fish swims.", "con ca boi", 0, "deck-a", "A1"));
        pool.add(word(5, "frog", "con ếch", "The frog jumps.", "con ech nhay", 0, "deck-a", "A1"));

        List<QuizGenerator.Question> questions =
                QuizGenerator.generate(pool, pool, 10, new Random(42));

        assertEquals(6, questions.size());
    }

    @Test
    public void generate_noLearnedWords_usesPoolSize() {
        List<QuizGenerator.Candidate> pool = learnedPool(4, 0);
        List<QuizGenerator.Question> questions =
                QuizGenerator.generate(pool, pool, 10, new Random(42));

        assertEquals(4, questions.size());
    }

    @Test
    public void generate_inProgressWordsComeBeforeFreshWords() {
        List<QuizGenerator.Candidate> pool = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            pool.add(word(i, "old" + i, "nghia old " + i, "I use old" + i + ".", "cu " + i,
                    2, "deck-a", "A1"));
        }
        for (int i = 5; i <= 10; i++) {
            pool.add(word(i, "new" + i, "nghia new " + i, "I use new" + i + ".", "moi " + i,
                    0, "deck-a", "A1"));
        }

        List<QuizGenerator.Question> questions =
                QuizGenerator.generate(pool, pool, 10, new Random(42));

        assertEquals(8, questions.size());
        for (int i = 0; i < 4; i++) {
            assertTrue("câu đầu phải là từ đang học: " + questions.get(i).wordId(),
                    questions.get(i).wordId() <= 4);
        }
        for (int i = 4; i < 8; i++) {
            assertTrue("sau từ đang học mới tới từ mới: " + questions.get(i).wordId(),
                    questions.get(i).wordId() >= 5);
        }
    }

    @Test
    public void generate_poolSmallerThanQuestionCount_repeatsWords() {
        List<QuizGenerator.Candidate> pool = learnedPool(3, 2);
        List<QuizGenerator.Question> questions =
                QuizGenerator.generate(pool, pool, 10, new Random(42));

        assertEquals(6, questions.size());
        Set<Long> ids = new HashSet<>();
        for (QuizGenerator.Question question : questions) {
            ids.add(question.wordId());
        }
        assertEquals(3, ids.size());
    }

    @Test
    public void generate_mcqHasFourDistinctOptionsContainingAnswer() {
        List<QuizGenerator.Candidate> pool = learnedPool(6, 2);
        List<QuizGenerator.Question> questions =
                QuizGenerator.generate(pool, pool, 10, new Random(42));

        int checked = 0;
        for (QuizGenerator.Question question : questions) {
            if (question.type() == QuizQuestionType.FILL || question.type() == QuizQuestionType.REORDER) {
                assertTrue(question.options().isEmpty());
                continue;
            }
            checked++;
            assertEquals("câu " + question.type(), 4, question.options().size());
            assertTrue(question.options().contains(question.answer()));
            assertEquals(4, new HashSet<>(question.options()).size());
            for (String option : question.options()) {
                assertNotNull(option);
                assertFalse(option.isBlank());
            }
        }
        assertTrue("phải có câu trắc nghiệm để kiểm tra", checked >= 6);
    }

    @Test
    public void generate_distractorsPreferSameDeckKey() {
        List<QuizGenerator.Candidate> pool = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            pool.add(word(i, "decka" + i, "nghia a" + i + "?" + i, "I use decka" + i + ".",
                    "cau a " + i, 2, "deck-a", "A1"));
        }
        List<QuizGenerator.Candidate> distractors = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            distractors.add(word(100 + i, "extradecka" + i, "nghia extra a " + i, null, null,
                    1, "deck-a", "A1"));
        }
        for (int i = 1; i <= 3; i++) {
            distractors.add(word(200 + i, "extradeckb" + i, "nghia extra b " + i, null, null,
                    1, "deck-b", "A1"));
        }

        Map<String, String> deckByValue = new HashMap<>();
        for (QuizGenerator.Candidate candidate : distractors) {
            deckByValue.put(candidate.term(), candidate.deckKey());
            deckByValue.put(candidate.meaning(), candidate.deckKey());
        }
        for (QuizGenerator.Candidate candidate : pool) {
            deckByValue.put(candidate.term(), candidate.deckKey());
            deckByValue.put(candidate.meaning(), candidate.deckKey());
        }

        List<QuizGenerator.Question> questions =
                QuizGenerator.generate(pool, distractors, 10, new Random(42));

        int checked = 0;
        for (QuizGenerator.Question question : questions) {
            if (question.type() == QuizQuestionType.FILL || question.type() == QuizQuestionType.REORDER) {
                continue;
            }
            checked++;
            for (String option : question.options()) {
                assertEquals("nhiễu phải cùng chủ đề: " + option, "deck-a", deckByValue.get(option));
            }
        }
        assertTrue(checked >= 6);
    }

    @Test
    public void generate_fillReplacesWholeWordWithBlank() {
        List<QuizGenerator.Candidate> pool = new ArrayList<>();
        String[] terms = {"apple", "banana", "cherry", "orange", "peach", "melon"};
        for (int i = 0; i < terms.length; i++) {
            String term = terms[i];
            pool.add(word(i + 1, term, "nghia " + i, "A " + term + " and a " + term + "x.",
                    "mot " + term, 2, "deck-a", "A1"));
        }
        Map<Long, QuizGenerator.Candidate> byId = byId(pool);

        List<QuizGenerator.Question> questions =
                QuizGenerator.generate(pool, pool, 10, new Random(42));

        int fills = 0;
        for (QuizGenerator.Question question : questions) {
            if (question.type() != QuizQuestionType.FILL) {
                continue;
            }
            fills++;
            String term = byId.get(question.wordId()).term();
            assertEquals("A ____ and a " + term + "x.", question.prompt());
            assertEquals(term, question.answer());
            assertFalse(question.prompt().contains("____" + term));
        }
        assertEquals(2, fills);
    }

    @Test
    public void generate_fillWithoutExampleIsReplacedByAnotherType() {
        List<QuizGenerator.Candidate> pool = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            pool.add(word(i + 1, "term" + i, "nghia so " + i, null, null, 2, "deck-a", "A1"));
        }

        List<QuizGenerator.Question> questions =
                QuizGenerator.generate(pool, pool, 10, new Random(42));

        assertEquals(10, questions.size());
        for (QuizGenerator.Question question : questions) {
            assertNotEquals("không có ví dụ thì không sinh câu điền từ", QuizQuestionType.FILL,
                    question.type());
        }
    }

    @Test
    public void generate_reorderTokensAreShuffledButReassembleTheSentence() {
        List<QuizGenerator.Candidate> pool = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String term = "word" + i;
            pool.add(word(i + 1, term, "nghia " + i, "The " + term + " sat on the mat",
                    "cau " + i, 2, "deck-a", "A1"));
        }

        List<QuizGenerator.Question> questions =
                QuizGenerator.generate(pool, pool, 10, new Random(42));

        int reorders = 0;
        for (QuizGenerator.Question question : questions) {
            if (question.type() != QuizQuestionType.REORDER) {
                continue;
            }
            reorders++;
            String answer = question.answer();
            assertEquals("gợi ý là bản dịch, không phải đáp án", "cau " + (question.wordId() - 1),
                    question.prompt());
            String joined = String.join(" ", question.tokens());
            assertNotEquals("token phải được xáo: " + answer, answer, joined);

            List<String> expected = new ArrayList<>(Arrays.asList(answer.split(" ")));
            List<String> actual = new ArrayList<>(question.tokens());
            Collections.sort(expected);
            Collections.sort(actual);
            assertEquals(expected, actual);
            assertTrue(AnswerChecker.isCorrect(QuizQuestionType.REORDER, answer, question));
            assertFalse(AnswerChecker.isCorrect(QuizQuestionType.REORDER, joined, question));
        }
        assertEquals(2, reorders);
    }

    @Test
    public void generate_reorderFallsBackToExampleTranslation() {
        List<QuizGenerator.Candidate> pool = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            pool.add(word(i + 1, "word" + i, "nghia " + i, null,
                    "con meo ngoi tren chiec chieu " + i, 2, "deck-a", "A1"));
        }

        List<QuizGenerator.Question> questions =
                QuizGenerator.generate(pool, pool, 10, new Random(42));

        int reorders = 0;
        for (QuizGenerator.Question question : questions) {
            if (question.type() != QuizQuestionType.REORDER) {
                continue;
            }
            reorders++;
            assertTrue(question.answer().startsWith("con meo ngoi"));
            long index = question.wordId() - 1;
            assertEquals("gợi ý là từ kèm nghĩa", "word" + index + " – nghia " + index, question.prompt());
        }
        assertTrue(reorders >= 2);
    }

    @Test
    public void mask_keepsFirstLetterAndWordGaps() {
        assertEquals("f _ _ _ _ _ _ _", QuizGenerator.mask("football"));
        assertEquals("t _ _ _   p _ _ _", QuizGenerator.mask(" take  part "));
        assertEquals("w _ _ _ - _ _", QuizGenerator.mask("warm-up"));
        assertEquals("", QuizGenerator.mask("  "));
    }

    @Test
    public void generate_neverProducesBlankQuestionOrOptions() {
        List<QuizGenerator.Candidate> pool = new ArrayList<>();
        pool.add(word(1, "cat", "con mèo", "The cat sleeps.", "con meo ngu", 2, "deck-a", "A1"));
        pool.add(word(2, "dog", null, null, null, 2, "deck-a", "A1"));
        pool.add(word(3, "bird", "con chim", null, null, 2, "deck-a", "A1"));
        pool.add(word(4, "fish", null, "The fish swims.", null, 2, "deck-a", "A1"));
        pool.add(word(5, "frog", "con ếch", null, null, 2, "deck-a", "A1"));
        pool.add(word(6, "duck", "con vịt", "The duck flies.", null, 2, "deck-a", "A1"));

        List<QuizGenerator.Question> questions =
                QuizGenerator.generate(pool, pool, 10, new Random(42));

        assertEquals(10, questions.size());
        for (QuizGenerator.Question question : questions) {
            assertNotNull(question.type());
            assertNotNull(question.prompt());
            assertFalse(question.prompt().isBlank());
            assertNotNull(question.answer());
            assertFalse(question.answer().isBlank());
            for (String option : question.options()) {
                assertFalse(option.isBlank());
            }
        }
    }

    @Test
    public void generate_emptyPoolReturnsEmptyList() {
        assertTrue(QuizGenerator.generate(List.of(), List.of(), 10, SEED_42).isEmpty());
        assertTrue(QuizGenerator.generate(null, null, 10, SEED_42).isEmpty());
    }

    @Test
    public void generate_sameSeedSameQuestions() {
        List<QuizGenerator.Candidate> pool = learnedPool(8, 2);
        List<QuizGenerator.Question> first = QuizGenerator.generate(pool, pool, 10, new Random(42));
        List<QuizGenerator.Question> second = QuizGenerator.generate(pool, pool, 10, new Random(42));
        assertEquals(first, second);
    }

    @Test
    public void questionCount_matchesBr020() {
        assertEquals(10, QuizGenerator.questionCount(6, 12, 10));
        assertEquals(6, QuizGenerator.questionCount(3, 12, 10));
        assertEquals(4, QuizGenerator.questionCount(0, 4, 10));
        assertEquals(1, QuizGenerator.questionCount(0, 20, 1));
        assertEquals(10, QuizGenerator.questionCount(5, 20, 10));
    }

    @Test
    public void canSubmitOrder_requiresAllTokensPlaced() {
        assertTrue(QuizGenerator.canSubmitOrder(false, 1, 0));
        assertTrue(QuizGenerator.canSubmitOrder(false, 3, 0));
        assertFalse("chưa xếp token thì không nộp", QuizGenerator.canSubmitOrder(false, 0, 0));
        assertFalse("còn token trong kho thì không nộp sớm", QuizGenerator.canSubmitOrder(false, 2, 1));
        assertFalse("đã trả lời thì không nộp lại", QuizGenerator.canSubmitOrder(true, 3, 0));
    }

    @Test
    public void generate_oneTokenExample_neverCreatesUnanswerableReorder() {
        List<QuizGenerator.Candidate> pool =
                List.of(word(1, "Hello", "xin chào", "Hello", "Xin chào", 2, "deck-a", "A1"));
        List<QuizGenerator.Question> questions = QuizGenerator.generate(pool, pool, 10, new Random(42));
        assertFalse(questions.isEmpty());
        for (QuizGenerator.Question question : questions) {
            if (question.type() == QuizQuestionType.REORDER) {
                assertTrue("REORDER phải có ít nhất 2 token", question.tokens().size() >= 2);
            }
        }
    }

    @Test
    public void firstMcq_isWellFormed() {
        List<QuizGenerator.Candidate> pool = learnedPool(6, 2);
        List<QuizGenerator.Question> questions =
                QuizGenerator.generate(pool, pool, 10, new Random(42));
        QuizGenerator.Question mcq = firstOfType(questions, QuizQuestionType.MCQ_TERM_MEANING);
        assertNotNull(mcq);
        assertEquals(4, mcq.options().size());
        assertTrue(mcq.options().contains(mcq.answer()));
        assertTrue(mcq.tokens().isEmpty());
    }

    @Test
    public void generate_fillAlwaysHasBlank_whenExampleMissingOrLacksTerm() {
        List<QuizGenerator.Candidate> pool = new ArrayList<>();
        pool.add(word(1, "cat", "con mèo", null, "con meo", 2, "deck-a", "A1"));
        pool.add(word(2, "dog", "con chó", "Animals bark loudly.", "con cho", 2, "deck-a", "A1"));
        pool.add(word(3, "bird", "con chim", "The bird sings.", "con chim", 2, "deck-a", "A1"));
        pool.add(word(4, "fish", "con cá", "", "con ca", 2, "deck-a", "A1"));
        pool.add(word(5, "frog", "con ếch", "A frog jumps.", "con ech", 2, "deck-a", "A1"));

        for (int seed = 0; seed < 20; seed++) {
            for (QuizGenerator.Question question :
                    QuizGenerator.generate(pool, pool, 10, new Random(seed))) {
                if (question.type() == QuizQuestionType.FILL) {
                    assertTrue("câu điền từ phải có chỗ trống: " + question.prompt(),
                            question.prompt().contains(QuizGenerator.BLANK));
                }
            }
        }
    }

    @Test
    public void generate_smallPoolWithExtraDistractors_hasFourOptions() {
        List<QuizGenerator.Candidate> pool = new ArrayList<>();
        pool.add(word(1, "cat", "con mèo", "The cat sleeps.", "con meo ngu", 2, "deck-a", "A1"));
        pool.add(word(2, "dog", "con chó", "The dog runs.", "con cho chay", 2, "deck-a", "A1"));
        List<QuizGenerator.Candidate> noise = new ArrayList<>(pool);
        for (int i = 10; i < 16; i++) {
            noise.add(word(i, "extra" + i, "nghia extra " + i, null, null, 0, "deck-b", "A1"));
        }

        int mcq = 0;
        for (QuizGenerator.Question question : QuizGenerator.generate(pool, noise, 10, new Random(7))) {
            if (!question.options().isEmpty()) {
                mcq++;
                assertEquals(QuizGenerator.MAX_OPTIONS, question.options().size());
            }
        }
        assertTrue(mcq > 0);
    }

    @Test
    public void generate_twoWordsWithSameMeaning_neverCreatesSingleOptionQuestion() {
        List<QuizGenerator.Candidate> pool = List.of(
                word(1, "big", "to lớn", "A big house.", "một ngôi nhà to lớn", 2, "deck-a", "A1"),
                word(2, "large", "to lớn", "A large room.", "một căn phòng to lớn", 2, "deck-a", "A1"));

        for (int seed = 0; seed < 20; seed++) {
            List<QuizGenerator.Question> questions =
                    QuizGenerator.generate(pool, pool, 10, new Random(seed));
            assertFalse(questions.isEmpty());
            for (QuizGenerator.Question question : questions) {
                if (question.type() == QuizQuestionType.MCQ_TERM_MEANING
                        || question.type() == QuizQuestionType.MCQ_MEANING_TERM
                        || question.type() == QuizQuestionType.LISTEN) {
                    assertTrue("câu chọn đáp án phải có ít nhất 2 lựa chọn: " + question.type(),
                            question.options().size() >= 2);
                }
            }
        }
    }
}
