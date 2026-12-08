package com.learninge.app.domain.rules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.learninge.app.domain.rules.CsvCodec.FormatException;
import com.learninge.app.domain.rules.CsvCodec.Row;

import org.junit.Test;

import java.util.List;

public class CsvCodecTest {
    private static final String HEADER = "term,reading,meaning,example,example_translation\n";

    @Test
    public void parse_plainRowsKeepLineNumbers() throws Exception {
        List<Row> rows = CsvCodec.parse(HEADER + "cat,/kæt/,con mèo,,\n\ndog,,con chó,,");
        assertEquals(2, rows.size());
        assertEquals(2, rows.get(0).line());
        assertEquals(4, rows.get(1).line());
        assertEquals(List.of("dog", "", "con chó", "", ""), rows.get(1).cells());
    }

    @Test
    public void parse_quotesCommasAndNewlines() throws Exception {
        List<Row> rows = CsvCodec.parse(HEADER + "apple,,\"quả \"\"táo\"\"\",\"I eat, daily.\",\"dòng 1\ndòng 2\"\nx,,y,,");
        assertEquals("quả \"táo\"", rows.get(0).cells().get(2));
        assertEquals("I eat, daily.", rows.get(0).cells().get(3));
        assertEquals("dòng 1\ndòng 2", rows.get(0).cells().get(4));
        assertEquals(4, rows.get(1).line());
    }

    @Test
    public void parse_acceptsBomAndWindowsLineEnds() throws Exception {
        List<Row> rows = CsvCodec.parse("\uFEFF" + HEADER.replace("\n", "\r\n") + "cat,,mèo,,\r\n");
        assertEquals(List.of("cat", "", "mèo", "", ""), rows.get(0).cells());
    }

    @Test
    public void parse_emptyFile_fails() {
        assertThrows(FormatException.class, () -> CsvCodec.parse(""));
        assertThrows(FormatException.class, () -> CsvCodec.parse("﻿\n \n"));
    }

    @Test
    public void parse_headerColumnsInAnyOrderOrVietnamese() throws Exception {
        assertEquals(List.of("a", "", "b", "", ""), CsvCodec.parse("từ,nghĩa\na,b").get(0).cells());
        assertEquals(List.of("cat", "/kæt/", "mèo", "", ""),
                CsvCodec.parse("Meaning,Word,IPA\nmèo,cat,/kæt/").get(0).cells());
        assertTrue(CsvCodec.parse("reading,term,meaning,example,example_translation\n").isEmpty());
    }

    @Test
    public void parse_quizletTabsWithoutHeader() throws Exception {
        List<Row> rows = CsvCodec.parse("apple\tquả táo\nrun out of\thết, cạn\n");
        assertEquals(List.of("apple", "", "quả táo", "", ""), rows.get(0).cells());
        assertEquals(List.of("run out of", "", "hết, cạn", "", ""), rows.get(1).cells());
    }

    @Test
    public void parse_excelSemicolonsAndMissingTrailingCells() throws Exception {
        List<Row> rows = CsvCodec.parse("term;reading;meaning;example;example_translation\ncat;;mèo\ndog\n");
        assertEquals(List.of("cat", "", "mèo", "", ""), rows.get(0).cells());
        assertEquals("thiếu cột nghĩa thì giữ nguyên để báo lỗi dòng", List.of("dog"), rows.get(1).cells());
    }

    @Test
    public void parse_ankiPreambleHtmlAndTags() throws Exception {
        List<Row> rows = CsvCodec.parse("#separator:tab\n#html:true\n#tags column:4\n"
                + "<b>book</b>\tquyển&nbsp;sách<br>cuốn sách\tI read a book.\tvocab::A1\n");
        assertEquals(1, rows.size());
        assertEquals(4, rows.get(0).line());
        assertEquals(List.of("book", "", "quyển sách cuốn sách", "I read a book.", ""), rows.get(0).cells());
        assertEquals(List.of("cat", "", "mèo", "", ""),
                CsvCodec.parse("#separator:tab\n#columns:Front\tTags\tBack\n#tags column:2\ncat\tA1\tmèo")
                        .get(0).cells());
    }

    @Test
    public void parse_adminExportWithUidColumn() throws Exception {
        List<Row> rows = CsvCodec.parse("﻿term,reading,meaning,example,example_translation,uid\n"
                + "cat,/kæt/,con mèo,,,T05-0001\n");
        assertEquals(1, rows.size());
        assertEquals(List.of("cat", "/kæt/", "con mèo", "", ""), rows.get(0).cells());
    }

    @Test
    public void parse_adminFormulaGuardPrefixIsRemovedOnce() throws Exception {
        List<Row> rows = CsvCodec.parse("term,meaning\n"
                + "'-ing,'=sum\n"
                + "'+1,'@home\n"
                + "''-x,'cause\n"
                + "\"'\tx\",'\n");
        assertEquals(List.of("-ing", "", "=sum", "", ""), rows.get(0).cells());
        assertEquals(List.of("+1", "", "@home", "", ""), rows.get(1).cells());
        assertEquals(List.of("''-x", "", "'cause", "", ""), rows.get(2).cells());
        assertEquals(List.of("\tx", "", "'", "", ""), rows.get(3).cells());
    }

    @Test
    public void parse_singleColumnRowKeptForError() throws Exception {
        assertEquals(List.of("lonely"), CsvCodec.parse("lonely\n").get(0).cells());
    }

    @Test
    public void parse_unclosedQuote_fails() {
        FormatException error = assertThrows(FormatException.class, () -> CsvCodec.parse(HEADER + "a,,\"b,,\n"));
        assertTrue(error.getMessage().contains("dòng 2"));
    }

    @Test
    public void parse_headerOnly_hasNoRows() throws Exception {
        assertTrue(CsvCodec.parse(HEADER).isEmpty());
    }

    @Test
    public void format_roundTripsEveryCell() throws Exception {
        WordInput word = new WordInput("a,b", "/x/", "nghĩa \"1\"", "dòng 1\ndòng 2", null);
        String csv = CsvCodec.format(List.of(word));
        assertTrue(csv.startsWith("\uFEFFterm,reading"));
        List<String> cells = CsvCodec.parse(csv).get(0).cells();
        assertEquals(List.of("a,b", "/x/", "nghĩa \"1\"", "dòng 1\ndòng 2", ""), cells);
    }
}
