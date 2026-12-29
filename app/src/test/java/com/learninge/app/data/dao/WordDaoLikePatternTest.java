package com.learninge.app.data.dao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.learninge.app.domain.rules.TextNormalizer;

import org.junit.Test;

import java.util.regex.Pattern;

public class WordDaoLikePatternTest {

    @Test
    public void escapeLike_escapesBackslashPercentAndUnderscore() {
        assertEquals("", WordDao.escapeLike(null));
        assertEquals("", WordDao.escapeLike(""));
        assertEquals("100\\%", WordDao.escapeLike("100%"));
        assertEquals("foo\\_bar", WordDao.escapeLike("foo_bar"));
        assertEquals("a\\\\b", WordDao.escapeLike("a\\b"));
        assertEquals("50\\%\\_a\\\\b", WordDao.escapeLike("50%_a\\b"));
    }

    @Test
    public void likePattern_escapesWildcardsAndStripsVietnameseMarks() {
        assertNull(WordDao.likePattern(null));
        assertNull(WordDao.likePattern("   "));
        assertEquals("%\\%%", WordDao.likePattern("%"));
        assertEquals("%\\_%", WordDao.likePattern("_"));
        assertEquals("%\\\\%", WordDao.likePattern("\\"));
        assertEquals("%ca phe 100\\%%", WordDao.likePattern("  Cà Phê 100% "));
    }

    @Test
    public void rawLikePattern_preservesJapaneseDakutenAndNormalizesNfkc() {
        assertNull(WordDao.rawLikePattern(null));
        assertNull(WordDao.rawLikePattern("   "));
        assertEquals("%ありがとう%", WordDao.rawLikePattern("ありがとう"));
        // Half-width katakana with handakuten normalizes via NFKC to full-width パン.
        assertEquals("%パン%", WordDao.rawLikePattern("ﾊﾟﾝ"));
        assertEquals("%が\\_50\\%\\\\%", WordDao.rawLikePattern("が_50%\\"));
    }

    @Test
    public void likePatterns_matchSqlLikeWithBackslashEscapeCorrectly() {
        String percentPattern = WordDao.likePattern("%");
        assertTrue(sqlLikeMatches("discount 100%", percentPattern));
        assertFalse(sqlLikeMatches("apple", percentPattern));

        String underscorePattern = WordDao.likePattern("_");
        assertTrue(sqlLikeMatches("a_b", underscorePattern));
        assertFalse(sqlLikeMatches("a", underscorePattern));

        String backslashPattern = WordDao.likePattern("\\");
        assertTrue(sqlLikeMatches("c:\\temp", backslashPattern));
        assertFalse(sqlLikeMatches("ctemp", backslashPattern));

        String jaTerm = TextNormalizer.searchKey("ありがとう", "ja");
        String jaNoDakuten = TextNormalizer.searchKey("ありかとう", "ja");
        String jaRawPattern = WordDao.rawLikePattern("ありがとう");
        assertTrue(sqlLikeMatches(jaTerm, jaRawPattern));
        assertFalse(sqlLikeMatches(jaNoDakuten, jaRawPattern));
    }

    /**
     * Simulates SQLite {@code value LIKE pattern ESCAPE '\'}.
     */
    private static boolean sqlLikeMatches(String value, String pattern) {
        StringBuilder regex = new StringBuilder("^");
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '\\' && i + 1 < pattern.length()) {
                regex.append(Pattern.quote(String.valueOf(pattern.charAt(++i))));
            } else if (c == '%') {
                regex.append(".*");
            } else if (c == '_') {
                regex.append('.');
            } else {
                regex.append(Pattern.quote(String.valueOf(c)));
            }
        }
        regex.append('$');
        return Pattern.compile(regex.toString(), Pattern.DOTALL).matcher(value).matches();
    }
}
