package com.learninge.app.domain.rules;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class AnswerCheckerTest {

    private static QuizGenerator.Question question(QuizQuestionType type, String answer) {
        return new QuizGenerator.Question(type, 1L, "prompt", answer, List.of(), List.of());
    }

    @Test
    public void mcq_requiresExactMatch() {
        QuizGenerator.Question question = question(QuizQuestionType.MCQ_TERM_MEANING, "xin chào");
        assertTrue(AnswerChecker.isCorrect(QuizQuestionType.MCQ_TERM_MEANING, "xin chào", question));
        assertFalse(AnswerChecker.isCorrect(QuizQuestionType.MCQ_TERM_MEANING, "Xin chào", question));
        assertFalse(AnswerChecker.isCorrect(QuizQuestionType.MCQ_TERM_MEANING, " xin chào", question));
        assertFalse(AnswerChecker.isCorrect(QuizQuestionType.MCQ_TERM_MEANING, "xin chao", question));
    }

    @Test
    public void listen_requiresExactMatch() {
        QuizGenerator.Question question = question(QuizQuestionType.LISTEN, "apple");
        assertTrue(AnswerChecker.isCorrect(QuizQuestionType.LISTEN, "apple", question));
        assertFalse(AnswerChecker.isCorrect(QuizQuestionType.LISTEN, "Apple", question));
    }

    @Test
    public void fill_ignoresCaseAndOuterSpaces_br025() {
        QuizGenerator.Question question = question(QuizQuestionType.FILL, "apple");
        assertTrue(AnswerChecker.isCorrect(QuizQuestionType.FILL, " Apple ", question));
        assertTrue(AnswerChecker.isCorrect(QuizQuestionType.FILL, "APPLE", question));
        assertTrue(AnswerChecker.isCorrect(QuizQuestionType.FILL, "apple", question));
        assertFalse(AnswerChecker.isCorrect(QuizQuestionType.FILL, "apples", question));
        assertFalse(AnswerChecker.isCorrect(QuizQuestionType.FILL, " app le ", question));
    }

    @Test
    public void reorder_joinsTokensAndNormalizesSpaces() {
        QuizGenerator.Question question =
                question(QuizQuestionType.REORDER, "the cat sat on the mat");
        assertTrue(AnswerChecker.isCorrect(QuizQuestionType.REORDER,
                "the cat sat on the mat", question));
        assertTrue(AnswerChecker.isCorrect(QuizQuestionType.REORDER,
                "the  cat sat   on the mat ", question));
        assertFalse(AnswerChecker.isCorrect(QuizQuestionType.REORDER,
                "the cat on sat the mat", question));
        assertFalse(AnswerChecker.isCorrect(QuizQuestionType.REORDER, "the cat", question));
    }

    @Test
    public void nullOrBlankAnswer_isAlwaysWrong() {
        for (QuizQuestionType type : QuizQuestionType.values()) {
            QuizGenerator.Question question = question(type, "apple");
            assertFalse(type.name(), AnswerChecker.isCorrect(type, null, question));
            assertFalse(type.name(), AnswerChecker.isCorrect(type, "", question));
            assertFalse(type.name(), AnswerChecker.isCorrect(type, "   ", question));
            assertFalse(type.name(), AnswerChecker.isCorrect(type, "apple", null));
            assertFalse(type.name(), AnswerChecker.isCorrect(null, "apple", question));
        }
    }
}
