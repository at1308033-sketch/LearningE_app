package com.learninge.app.domain.rules;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Đọc/ghi CSV từ vựng theo RFC 4180. Java thuần.
 *
 * <p>Ghi luôn theo mẫu của app ({@link #HEADER}). Đọc thì nhận thêm tệp của ứng dụng học từ khác: phân cách bằng
 * phẩy, chấm phẩy hoặc tab (Quizlet, Excel, Anki), có hoặc không có dòng tiêu đề, cột đặt tên tiếng Anh hoặc tiếng
 * Việt theo thứ tự bất kỳ, dòng "#separator:..." của Anki và thẻ HTML trong ô.</p>
 */
public final class CsvCodec {
    public static final List<String> HEADER = List.of("term", "reading", "meaning", "example", "example_translation");

    private static final char BOM = '\uFEFF';
    private static final char QUOTE = '"';
    private static final int TERM = 0;
    private static final int READING = 1;
    private static final int MEANING = 2;
    private static final int EXAMPLE = 3;
    private static final int TRANSLATION = 4;
    // Cột có tên nhưng app không dùng (uid của trang admin, từ loại, thẻ Anki): bỏ qua, không làm hỏng tiêu đề.
    private static final int IGNORED = -1;
    private static final Map<String, Integer> COLUMN_NAMES = columnNames();
    private static final String FORMULA_START = "=+-@\t\r";
    private static final Pattern HTML_TAG = Pattern.compile(
            "</?(br|div|p|span|b|i|u|strong|em|font|sup|sub|ruby|rt|rb|ul|ol|li|a|img)\\b[^>]*>",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern LINE_BREAK_TAG = Pattern.compile("<(br|/div|/p|/li)\\b[^>]*>",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SPACES = Pattern.compile("[ \\t\\u00A0]+");

    /**
     * Một bản ghi và số dòng bắt đầu của nó trong tệp (dòng đầu tiên là 1).
     */
    public record Row(int line, List<String> cells) {
    }

    /**
     * Tệp không đúng định dạng; thông điệp hiện được cho người dùng.
     */
    public static final class FormatException extends Exception {
        public FormatException(String message) {
            super(message);
        }
    }

    private CsvCodec() {
    }

    /**
     * Các dòng dữ liệu, không gồm dòng tiêu đề và dòng trống. Dòng đọc được có đúng 5 ô theo thứ tự {@link #HEADER};
     * dòng không khớp bố cục cột (thiếu ô so với dòng tiêu đề, hoặc chỉ có một ô) giữ nguyên ô để báo lỗi dòng.
     */
    public static List<Row> parse(String text) throws FormatException {
        String content = !text.isEmpty() && text.charAt(0) == BOM ? text.substring(1) : text;
        StringBuilder body = new StringBuilder(content.length());
        Character separator = null;
        boolean isHtml = false;
        int tagsColumn = -1;
        boolean isPreamble = true;
        // Dòng "#key:value" đầu tệp Anki: thay bằng dòng trống để số dòng báo lỗi vẫn đúng; "#columns:" là tiêu đề.
        for (String line : content.split("\n", -1)) {
            String trimmedLine = line.strip();
            if (isPreamble && trimmedLine.startsWith("#") && trimmedLine.contains(":")) {
                String key = trimmedLine.substring(1, trimmedLine.indexOf(':')).strip().toLowerCase(Locale.ROOT);
                String value = trimmedLine.substring(trimmedLine.indexOf(':') + 1).strip().toLowerCase(Locale.ROOT);
                if (key.equals("separator")) {
                    separator = separatorNamed(value);
                } else if (key.equals("html")) {
                    isHtml = value.equals("true");
                } else if (key.equals("tags column")) {
                    tagsColumn = parseIndex(value);
                } else if (key.equals("columns")) {
                    body.append(trimmedLine.substring(trimmedLine.indexOf(':') + 1).strip());
                }
                body.append('\n');
                continue;
            }
            if (!trimmedLine.isEmpty()) {
                isPreamble = false;
            }
            body.append(line).append('\n');
        }
        String data = body.substring(0, Math.max(0, body.length() - 1));
        List<Row> rows = split(data, separator != null ? separator : guessSeparator(data));
        rows.removeIf(row -> row.cells().stream().allMatch(String::isBlank));
        if (rows.isEmpty()) {
            throw new FormatException("tệp không có dòng nào");
        }
        int[] header = headerColumns(withoutColumn(rows.get(0).cells(), tagsColumn));
        List<Row> result = new ArrayList<>();
        for (Row row : header == null ? rows : rows.subList(1, rows.size())) {
            List<String> kept = withoutColumn(row.cells(), tagsColumn);
            List<String> cells = isHtml ? stripHtmlAll(kept) : kept;
            result.add(new Row(row.line(), header == null ? byPosition(cells) : byHeader(cells, header)));
        }
        return result;
    }

    /**
     * Cột của dòng tiêu đề theo thứ tự {@link #HEADER}; null nếu dòng đầu không phải tiêu đề (là từ đầu tiên).
     */
    private static int[] headerColumns(List<String> cells) {
        int[] columns = new int[cells.size()];
        boolean hasTerm = false;
        boolean hasMeaning = false;
        for (int i = 0; i < cells.size(); i++) {
            String name = Normalizer.normalize(cells.get(i).strip(), Normalizer.Form.NFC).toLowerCase(Locale.ROOT)
                    .replace(' ', '_');
            if (name.isEmpty()) {
                columns[i] = -1;
                continue;
            }
            Integer field = COLUMN_NAMES.get(name);
            if (field == null) {
                return null;
            }
            columns[i] = field;
            hasTerm |= field == TERM;
            hasMeaning |= field == MEANING;
        }
        return hasTerm && hasMeaning ? columns : null;
    }

    private static List<String> byHeader(List<String> cells, int[] header) {
        if (cells.size() < header.length && !hasOnlyBlankAfter(cells, header)) {
            return cells;
        }
        String[] result = {"", "", "", "", ""};
        for (int i = 0; i < Math.min(cells.size(), header.length); i++) {
            if (header[i] >= 0 && result[header[i]].isEmpty()) {
                result[header[i]] = clean(cells.get(i));
            }
        }
        return List.of(result);
    }

    // Excel bỏ các ô trống cuối dòng: thiếu ô mà các cột thiếu đều là cột phụ thì vẫn nhận.
    private static boolean hasOnlyBlankAfter(List<String> cells, int[] header) {
        for (int i = cells.size(); i < header.length; i++) {
            if (header[i] == TERM || header[i] == MEANING) {
                return false;
            }
        }
        return true;
    }

    /**
     * Không có tiêu đề: 2 cột là từ, nghĩa (Quizlet, Anki); 3–4 cột thêm ví dụ, dịch ví dụ; từ 5 cột là mẫu của
     * app. Cột thừa (như thẻ Anki) bỏ qua.
     */
    private static List<String> byPosition(List<String> cells) {
        if (cells.size() < 2) {
            return cells;
        }
        int[] order = cells.size() >= HEADER.size() ? new int[]{TERM, READING, MEANING, EXAMPLE, TRANSLATION}
                : new int[]{TERM, MEANING, EXAMPLE, TRANSLATION};
        String[] result = {"", "", "", "", ""};
        for (int i = 0; i < Math.min(cells.size(), order.length); i++) {
            result[order[i]] = clean(cells.get(i));
        }
        return List.of(result);
    }

    // Cột thẻ của Anki ("#tags column:3", đếm từ 1) không phải nội dung từ: bỏ đi.
    private static List<String> withoutColumn(List<String> cells, int column) {
        if (column < 0 || column >= cells.size()) {
            return cells;
        }
        List<String> result = new ArrayList<>(cells);
        result.remove(column);
        return result;
    }

    private static int parseIndex(String value) {
        try {
            return Integer.parseInt(value.strip()) - 1;
        } catch (NumberFormatException notNumber) {
            return -1;
        }
    }

    private static Character separatorNamed(String value) {
        switch (value) {
            case "tab":
            case "\t":
                return '\t';
            case "comma":
            case ",":
                return ',';
            case "semicolon":
            case ";":
                return ';';
            case "pipe":
            case "|":
                return '|';
            default:
                return null;
        }
    }

    // Dòng đầu có tab thì là tab (Quizlet, Anki), không thì phẩy hay chấm phẩy (Excel máy Việt) xuất hiện nhiều hơn.
    private static char guessSeparator(String data) {
        String first = "";
        for (String line : data.split("\n")) {
            if (!line.isBlank()) {
                first = line;
                break;
            }
        }
        if (first.indexOf('\t') >= 0) {
            return '\t';
        }
        long commas = first.chars().filter(c -> c == ',').count();
        long semicolons = first.chars().filter(c -> c == ';').count();
        return semicolons > commas ? ';' : ',';
    }

    private static List<String> stripHtmlAll(List<String> cells) {
        List<String> result = new ArrayList<>(cells.size());
        cells.forEach(cell -> result.add(stripHtml(cell)));
        return result;
    }

    static String stripHtml(String cell) {
        String text = LINE_BREAK_TAG.matcher(cell).replaceAll(" ");
        text = HTML_TAG.matcher(text).replaceAll("");
        text = text.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&#39;", "'").replace("&amp;", "&");
        return SPACES.matcher(text).replaceAll(" ").strip();
    }

    // Ô có thẻ HTML rõ ràng (tệp Anki xuất kèm HTML) thì bỏ thẻ; còn lại chỉ cắt khoảng trắng hai đầu.
    private static String clean(String cell) {
        return withoutFormulaGuard(HTML_TAG.matcher(cell).find() ? stripHtml(cell) : cell.strip());
    }

    // Admin xuất ô bắt đầu bằng = + - @ (hoặc tab, CR) kèm dấu ' đứng đầu để Excel không coi là công thức; khi nhập
    // lại thì bỏ đúng một dấu ' đó. Ô như 'cause (sau ' không phải ký tự công thức) giữ nguyên.
    private static String withoutFormulaGuard(String cell) {
        return cell.length() > 1 && cell.charAt(0) == '\'' && FORMULA_START.indexOf(cell.charAt(1)) >= 0
                ? cell.substring(1) : cell;
    }

    private static Map<String, Integer> columnNames() {
        Map<String, Integer> names = new HashMap<>();
        for (String name : List.of("term", "word", "front", "vocabulary", "vocab", "english", "question", "từ",
                "từ_vựng", "tu", "tu_vung", "từ_mới", "tiếng_anh", "expression", "kanji")) {
            names.put(name, TERM);
        }
        for (String name : List.of("reading", "ipa", "phonetic", "pronunciation", "phiên_âm", "phien_am", "kana",
                "furigana", "hiragana", "cách_đọc")) {
            names.put(name, READING);
        }
        for (String name : List.of("meaning", "meaning_vi", "definition", "back", "answer", "vietnamese", "nghĩa",
                "nghia", "tiếng_việt", "dịch_nghĩa", "định_nghĩa")) {
            names.put(name, MEANING);
        }
        for (String name : List.of("example", "sentence", "example_sentence", "ví_dụ", "vi_du", "câu_ví_dụ")) {
            names.put(name, EXAMPLE);
        }
        for (String name : List.of("example_translation", "translation", "sentence_translation", "dịch_ví_dụ",
                "nghĩa_ví_dụ", "dịch_câu", "example_meaning")) {
            names.put(name, TRANSLATION);
        }
        for (String name : List.of("uid", "id", "pos", "part_of_speech", "từ_loại", "tags", "tag")) {
            names.put(name, IGNORED);
        }
        return names;
    }

    /**
     * Nội dung tệp xuất, có BOM để Excel mở đúng tiếng Việt.
     */
    public static String format(List<WordInput> words) {
        StringBuilder out = new StringBuilder().append(BOM);
        appendRow(out, HEADER);
        for (WordInput word : words) {
            appendRow(out, List.of(text(word.term()), text(word.reading()), text(word.meaning()),
                    text(word.example()), text(word.exampleTranslation())));
        }
        return out.toString();
    }

    private static List<Row> split(String content, char separator) throws FormatException {
        List<Row> rows = new ArrayList<>();
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean isQuoted = false;
        int line = 1;
        int rowLine = 1;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (c == '\n') {
                line++;
            }
            if (isQuoted) {
                boolean isEscaped = c == QUOTE && i + 1 < content.length() && content.charAt(i + 1) == QUOTE;
                if (isEscaped) {
                    cell.append(QUOTE);
                    i++;
                } else if (c == QUOTE) {
                    isQuoted = false;
                } else {
                    cell.append(c);
                }
            } else if (c == QUOTE && cell.length() == 0) {
                isQuoted = true;
            } else if (c == separator) {
                cells.add(take(cell));
            } else if (c == '\n') {
                cells.add(take(cell));
                rows.add(new Row(rowLine, cells));
                cells = new ArrayList<>();
                rowLine = line;
            } else if (c != '\r') {
                cell.append(c);
            }
        }
        if (isQuoted) {
            throw new FormatException("dòng " + rowLine + " thiếu dấu nháy đóng");
        }
        if (cell.length() > 0 || !cells.isEmpty()) {
            cells.add(take(cell));
            rows.add(new Row(rowLine, cells));
        }
        return rows;
    }

    private static String take(StringBuilder cell) {
        String value = cell.toString();
        cell.setLength(0);
        return value;
    }

    private static void appendRow(StringBuilder out, List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                out.append(',');
            }
            out.append(escape(cells.get(i)));
        }
        out.append("\r\n");
    }

    private static String escape(String cell) {
        boolean needsQuotes = cell.indexOf(',') >= 0 || cell.indexOf(QUOTE) >= 0 || cell.indexOf('\n') >= 0
                || cell.indexOf('\r') >= 0 || !cell.equals(cell.strip());
        return needsQuotes ? QUOTE + cell.replace("\"", "\"\"") + QUOTE : cell;
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}
