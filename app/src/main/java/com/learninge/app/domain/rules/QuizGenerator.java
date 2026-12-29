package com.learninge.app.domain.rules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sinh câu hỏi quiz chủ đề. Java thuần, không Android, không DB.
 *
 * <p>5 dạng câu hỏi xoay vòng đều nhau. Số câu: 10 (UI truyền), nhưng nếu chủ đề có ít hơn 5 từ
 * đã học thì chỉ hỏi 2 × số từ đã học; chủ đề chưa có tiến độ thì hỏi tối đa bằng số từ.
 */
public final class QuizGenerator {

    /** Số lựa chọn tối đa của câu trắc nghiệm (đáp án + 3 nhiễu). */
    public static final int MAX_OPTIONS = 4;
    /** Số nhiễu tối đa. */
    public static final int MAX_DISTRACTORS = 3;
    /** Ngưỡng: dưới 5 từ đã học thì bài quiz ngắn lại. */
    public static final int FULL_QUIZ_LEARNED_THRESHOLD = 5;
    /** Chỗ trống của câu điền từ. */
    public static final String BLANK = "____";

    /**
     * Nút "Kiểm tra" của câu sắp xếp chỉ bật khi đã đưa hết token vào câu trả lời.
     * Câu chỉ có một token vẫn nộp được sau khi đặt token đó; chưa đặt gì hoặc còn token trong kho
     * thì không cho nộp (tránh chấm sai vì nộp sớm).
     */
    public static boolean canSubmitOrder(boolean answered, int placedCount, int bankCount) {
        return !answered && placedCount > 0 && bankCount == 0;
    }

    private static final Pattern SPACES = Pattern.compile("\\s+");

    private QuizGenerator() {
    }

    /**
     * Một từ ứng viên. {@code box} là hộp Leitner (0 = chưa có tiến độ, 5 = đã thuộc),
     * {@code deckKey} dùng để ưu tiên nhiễu cùng chủ đề, {@code level} để ưu tiên cùng cấp.
     */
    public record Candidate(long wordId, String term, String reading, String meaning, String example,
                            String exampleTranslation, int box, String deckKey, String level) {
    }

    /**
     * Một câu hỏi đã sẵn sàng hiển thị. {@code options} rỗng với FILL/REORDER;
     * {@code tokens} rỗng trừ REORDER.
     */
    public record Question(QuizQuestionType type, long wordId, String prompt, String answer,
                           List<String> options, List<String> tokens) {
    }

    /**
     * Sinh danh sách câu hỏi.
     *
     * @param pool        các từ của chủ đề (đã kèm tiến độ Leitner)
     * @param distractors nguồn từ để làm đáp án nhiễu (có thể rộng hơn chủ đề); rỗng thì dùng {@code pool}
     * @param size        số câu mong muốn (UI truyền 10)
     * @param random      nguồn ngẫu nhiên, nên truyền bản có seed để tất định khi test
     */
    public static List<Question> generate(List<Candidate> pool, List<Candidate> distractors, int size,
                                          Random random) {
        List<Question> questions = new ArrayList<>();
        if (pool == null || pool.isEmpty() || size <= 0) {
            return questions;
        }
        Random rnd = random != null ? random : new Random(0);

        List<Candidate> valid = new ArrayList<>();
        for (Candidate candidate : pool) {
            if (candidate != null && !isBlank(candidate.term())) {
                valid.add(candidate);
            }
        }
        if (valid.isEmpty()) {
            return questions;
        }

        List<Candidate> noise = new ArrayList<>();
        if (distractors != null) {
            for (Candidate candidate : distractors) {
                if (candidate != null && !isBlank(candidate.term())) {
                    noise.add(candidate);
                }
            }
        }
        if (noise.isEmpty()) {
            noise.addAll(valid);
        }

        int learned = 0;
        for (Candidate candidate : valid) {
            if (candidate.box() >= 1) {
                learned++;
            }
        }
        int count = questionCount(learned, valid.size(), size);
        List<Candidate> ordered = priorityOrder(valid, rnd);
        List<QuizQuestionType> types = typeSequence(count, rnd);

        int cursor = 0;
        for (QuizQuestionType type : types) {
            Candidate word = ordered.get(cursor % ordered.size());
            cursor++;
            Question question = build(type, word, noise, rnd);
            if (question == null) {
                question = buildFallback(type, word, noise, rnd);
            }
            if (question != null) {
                questions.add(question);
            }
        }
        return questions;
    }

    /**
     * 10 câu, nhưng chủ đề có dưới 5 từ đã học thì chỉ 2 × số từ đã học (1..size).
     * Chưa có từ nào đã học thì hỏi tối đa bằng số từ của chủ đề.
     */
    static int questionCount(int learned, int poolSize, int size) {
        if (learned <= 0) {
            return Math.min(size, poolSize);
        }
        if (learned >= FULL_QUIZ_LEARNED_THRESHOLD) {
            return size;
        }
        return Math.max(1, Math.min(size, learned * 2));
    }

    /** Ưu tiên từ Đang học (1..4), rồi từ mới (0), cuối cùng từ đã thuộc (5); xáo trong từng nhóm. */
    private static List<Candidate> priorityOrder(List<Candidate> pool, Random rnd) {
        List<Candidate> inProgress = new ArrayList<>();
        List<Candidate> fresh = new ArrayList<>();
        List<Candidate> mastered = new ArrayList<>();
        for (Candidate candidate : pool) {
            if (candidate.box() >= 1 && candidate.box() <= 4) {
                inProgress.add(candidate);
            } else if (candidate.box() >= 5) {
                mastered.add(candidate);
            } else {
                fresh.add(candidate);
            }
        }
        Collections.shuffle(inProgress, rnd);
        Collections.shuffle(fresh, rnd);
        Collections.shuffle(mastered, rnd);
        List<Candidate> ordered = new ArrayList<>(pool.size());
        ordered.addAll(inProgress);
        ordered.addAll(fresh);
        ordered.addAll(mastered);
        return ordered;
    }

    /**
     * Chia đều {@code count} câu cho 5 dạng (10 câu = mỗi dạng 2 câu) và xen kẽ theo vòng;
     * thứ tự dạng được xáo bằng {@code rnd}.
     */
    private static List<QuizQuestionType> typeSequence(int count, Random rnd) {
        List<QuizQuestionType> order = new ArrayList<>(Arrays.asList(QuizQuestionType.values()));
        Collections.shuffle(order, rnd);
        int base = count / order.size();
        int extra = count % order.size();
        int[] remaining = new int[order.size()];
        for (int i = 0; i < order.size(); i++) {
            remaining[i] = base + (i < extra ? 1 : 0);
        }
        List<QuizQuestionType> sequence = new ArrayList<>(count);
        for (int round = 0; sequence.size() < count; round++) {
            boolean added = false;
            for (int i = 0; i < order.size() && sequence.size() < count; i++) {
                if (remaining[i] > round) {
                    sequence.add(order.get(i));
                    added = true;
                }
            }
            if (!added) {
                break;
            }
        }
        return sequence;
    }

    private static Question buildFallback(QuizQuestionType failed, Candidate word, List<Candidate> noise,
                                          Random rnd) {
        QuizQuestionType[] values = QuizQuestionType.values();
        for (int offset = 1; offset < values.length; offset++) {
            QuizQuestionType type = values[(failed.ordinal() + offset) % values.length];
            Question question = build(type, word, noise, rnd);
            if (question != null) {
                return question;
            }
        }
        return null;
    }

    private static Question build(QuizQuestionType type, Candidate word, List<Candidate> noise, Random rnd) {
        switch (type) {
            case MCQ_TERM_MEANING: {
                String answer = clean(word.meaning());
                if (answer == null) {
                    return null;
                }
                List<String> options = buildOptions(answer, word, noise, QuestionValues.MEANING, rnd);
                if (options.size() < 2) {
                    return null;
                }
                return new Question(type, word.wordId(), clean(word.term()), answer, options, List.of());
            }
            case MCQ_MEANING_TERM: {
                String prompt = clean(word.meaning());
                String answer = clean(word.term());
                if (prompt == null || answer == null) {
                    return null;
                }
                List<String> options = buildOptions(answer, word, noise, QuestionValues.TERM, rnd);
                if (options.size() < 2) {
                    return null;
                }
                return new Question(type, word.wordId(), prompt, answer, options, List.of());
            }
            case LISTEN: {
                String answer = clean(word.term());
                if (answer == null) {
                    return null;
                }
                List<String> options = buildOptions(answer, word, noise, QuestionValues.TERM, rnd);
                if (options.size() < 2) {
                    return null;
                }
                return new Question(type, word.wordId(), answer, answer, options, List.of());
            }
            case FILL: {
                String answer = clean(word.term());
                if (answer == null) {
                    return null;
                }
                String prompt = fillPrompt(word);
                if (prompt == null) {
                    return null;
                }
                return new Question(type, word.wordId(), prompt, answer, List.of(), List.of());
            }
            case REORDER: {
                String source = clean(word.example());
                String translation = clean(word.exampleTranslation());
                // Gợi ý không được chính là đáp án: câu ví dụ thì gợi ý bằng bản dịch,
                // chỉ có bản dịch thì gợi ý bằng từ và nghĩa của nó.
                String prompt = source != null && translation != null ? translation : termWithMeaning(word);
                if (source == null) {
                    source = translation;
                }
                if (source == null) {
                    return null;
                }
                String answer = collapse(source);
                List<String> tokens = new ArrayList<>(Arrays.asList(answer.split(" ")));
                // Một token không xếp được thành câu: chuyển sang dạng khác (buildFallback).
                if (tokens.size() < 2) {
                    return null;
                }
                Collections.shuffle(tokens, rnd);
                if (collapse(join(tokens)).equalsIgnoreCase(answer)) {
                    Collections.rotate(tokens, 1);
                }
                return new Question(type, word.wordId(), prompt, answer, List.of(), tokens);
            }
            default:
                return null;
        }
    }

    /** Câu điền từ: thay term (không phân biệt hoa thường, khớp nguyên từ) bằng {@link #BLANK}; null nếu không có chỗ trống. */
    private static String fillPrompt(Candidate word) {
        String example = clean(word.example());
        String term = clean(word.term());
        if (example != null && term != null) {
            Pattern pattern = Pattern.compile(
                    "(?<![\\p{L}\\p{N}])" + Pattern.quote(term) + "(?![\\p{L}\\p{N}])",
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
            Matcher matcher = pattern.matcher(example);
            if (matcher.find()) {
                return matcher.replaceAll(Matcher.quoteReplacement(BLANK));
            }
        }
        // Không tạo được chỗ trống: trả null để chuyển sang dạng câu khác.
        return null;
    }

    private static String termWithMeaning(Candidate word) {
        String term = clean(word.term());
        String meaning = clean(word.meaning());
        return meaning == null ? term : term + " – " + meaning;
    }

    /**
     * Gợi ý độ dài cho câu điền từ: giữ chữ cái đầu của mỗi từ, các chữ còn lại thành "_", giữ dấu nối và khoảng
     * cách giữa các từ. Ví dụ "football" → "f _ _ _ _ _ _ _".
     */
    public static String mask(String term) {
        String text = clean(term);
        if (text == null) {
            return "";
        }
        text = collapse(text);
        StringBuilder builder = new StringBuilder();
        boolean isFirstLetter = true;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            if (Character.isWhitespace(codePoint)) {
                builder.append("   ");
                isFirstLetter = true;
                continue;
            }
            if (builder.length() > 0 && builder.charAt(builder.length() - 1) != ' ') {
                builder.append(' ');
            }
            if (Character.isLetterOrDigit(codePoint) && !isFirstLetter) {
                builder.append('_');
            } else {
                builder.appendCodePoint(codePoint);
            }
            if (Character.isLetterOrDigit(codePoint)) {
                isFirstLetter = false;
            }
        }
        return builder.toString();
    }

    private enum QuestionValues {
        TERM {
            @Override
            String of(Candidate candidate) {
                return candidate.term();
            }
        },
        MEANING {
            @Override
            String of(Candidate candidate) {
                return candidate.meaning();
            }
        };

        abstract String of(Candidate candidate);
    }

    /**
     * Đáp án đúng + tối đa 3 nhiễu khác term/meaning của đáp án, không trùng nhau.
     * Ưu tiên cùng deckKey, thiếu thì cùng level, thiếu nữa lấy bất kỳ. Không đủ nhiễu thì giảm
     * số lựa chọn chứ không bịa chuỗi rỗng.
     */
    private static List<String> buildOptions(String answer, Candidate answerWord, List<Candidate> noise,
                                             QuestionValues values, Random rnd) {
        String answerTermKey = isBlank(answerWord.term()) ? null : TextNormalizer.normalize(answerWord.term());
        String answerMeaningKey =
                isBlank(answerWord.meaning()) ? null : TextNormalizer.normalize(answerWord.meaning());
        String answerKey = TextNormalizer.normalize(answer);

        List<String> sameDeck = new ArrayList<>();
        List<String> sameLevel = new ArrayList<>();
        List<String> others = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        seen.add(answerKey);

        for (Candidate candidate : noise) {
            String value = clean(values.of(candidate));
            if (value == null) {
                continue;
            }
            String valueKey = TextNormalizer.normalize(value);
            if (seen.contains(valueKey)) {
                continue;
            }
            if (answerTermKey != null && !isBlank(candidate.term())
                    && TextNormalizer.normalize(candidate.term()).equals(answerTermKey)) {
                continue;
            }
            if (answerMeaningKey != null && !isBlank(candidate.meaning())
                    && TextNormalizer.normalize(candidate.meaning()).equals(answerMeaningKey)) {
                continue;
            }
            seen.add(valueKey);
            if (!isBlank(answerWord.deckKey()) && !isBlank(candidate.deckKey())
                    && TextNormalizer.normalize(candidate.deckKey())
                    .equals(TextNormalizer.normalize(answerWord.deckKey()))) {
                sameDeck.add(value);
            } else if (!isBlank(answerWord.level()) && !isBlank(candidate.level())
                    && TextNormalizer.normalize(candidate.level())
                    .equals(TextNormalizer.normalize(answerWord.level()))) {
                sameLevel.add(value);
            } else {
                others.add(value);
            }
        }

        Collections.shuffle(sameDeck, rnd);
        Collections.shuffle(sameLevel, rnd);
        Collections.shuffle(others, rnd);
        List<String> options = new ArrayList<>(MAX_OPTIONS);
        options.add(answer);
        int distractors = 0;
        for (List<String> bucket : Arrays.asList(sameDeck, sameLevel, others)) {
            for (String value : bucket) {
                if (distractors >= MAX_DISTRACTORS) {
                    break;
                }
                options.add(value);
                distractors++;
            }
        }
        Collections.shuffle(options, rnd);
        return options;
    }

    private static String join(List<String> tokens) {
        StringBuilder builder = new StringBuilder();
        for (String token : tokens) {
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(token);
        }
        return builder.toString();
    }

    /** Bỏ khoảng trắng đầu/cuối và gộp khoảng trắng giữa các từ; giữ nguyên chữ hoa. */
    static String collapse(String text) {
        return SPACES.matcher(text.strip()).replaceAll(" ");
    }

    private static String clean(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
