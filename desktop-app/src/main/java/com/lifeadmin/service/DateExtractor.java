package com.lifeadmin.service;

import com.lifeadmin.model.DocumentType;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds dates in text produced by OCR and ranks them by how likely each one is
 * the date the user cares about (date of birth, expiry date, EMI due date...).
 *
 * <p>Numeric dates are read day-first (12/03/2025 = 12 March 2025), which is
 * the convention on Indian documents; if that is impossible but month-first
 * works (03/25/2025), month-first is used.
 */
public final class DateExtractor {

    private static final String MONTH =
            "(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?"
            + "|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)";

    private static final Pattern ISO =
            Pattern.compile("(?<!\\d)(\\d{4})\\s*[-/.]\\s*(\\d{1,2})\\s*[-/.]\\s*(\\d{1,2})(?!\\d)");
    private static final Pattern NUMERIC =
            Pattern.compile("(?<!\\d)(\\d{1,2})\\s*[-/.]\\s*(\\d{1,2})\\s*[-/.]\\s*(\\d{4}|\\d{2})(?!\\d)");
    private static final Pattern DAY_MONTH_YEAR = Pattern.compile(
            "(?<!\\d)(\\d{1,2})(?:st|nd|rd|th)?[\\s\\-/.,]*(?:of\\s+)?" + MONTH + "[a-z]*[\\s\\-/.,']*(\\d{4}|\\d{2})(?!\\d)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MONTH_DAY_YEAR = Pattern.compile(
            "(?<![a-z])" + MONTH + "[a-z]*[\\s\\-/.]*(\\d{1,2})(?:st|nd|rd|th)?[\\s,\\-/.]*(\\d{4})(?!\\d)",
            Pattern.CASE_INSENSITIVE);

    /** Labels that mean "this is not the date you want" (issue dates, print dates...). */
    private static final List<String> MISLEADING_LABELS =
            List.of("issue", "issued", "registration", "registered", "printed", "print date", "generated");

    private DateExtractor() {
    }

    /** The most likely date in {@code text} for this document type, if any date was found. */
    public static Optional<LocalDate> bestDate(String text, DocumentType type) {
        List<DateCandidate> all = extract(text, type);
        return all.isEmpty() ? Optional.empty() : Optional.of(all.get(0).date());
    }

    /** Every date found in {@code text}, best candidate first. */
    public static List<DateCandidate> extract(String text, DocumentType type) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String clean = fixCommonOcrMistakes(text);
        List<int[]> taken = new ArrayList<>();
        List<DateCandidate> found = new ArrayList<>();

        // Most specific patterns first, so "2024-05-06" is not also read as "24-05-06".
        collect(ISO, clean, type, taken, found, m -> date(m.group(1), m.group(2), m.group(3)));
        collect(DAY_MONTH_YEAR, clean, type, taken, found, m -> date(m.group(3), month(m.group(2)), m.group(1)));
        collect(MONTH_DAY_YEAR, clean, type, taken, found, m -> date(m.group(3), month(m.group(1)), m.group(2)));
        collect(NUMERIC, clean, type, taken, found, m -> dayFirstOrMonthFirst(m.group(1), m.group(2), m.group(3)));

        Comparator<DateCandidate> byDate = Comparator.comparing(DateCandidate::date);
        if (type.preferLatestDate()) {
            byDate = byDate.reversed();
        }
        found.sort(Comparator.comparingInt(DateCandidate::score).reversed().thenComparing(byDate));
        return found;
    }

    private interface DateParser {
        LocalDate parse(Matcher m);
    }

    private static void collect(Pattern pattern, String text, DocumentType type,
                                List<int[]> taken, List<DateCandidate> out, DateParser parser) {
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            int start = m.start();
            int end = m.end();
            if (overlaps(taken, start, end)) {
                continue;
            }
            LocalDate date = parser.parse(m);
            if (date == null || date.getYear() < 1900 || date.getYear() > 2100) {
                continue;
            }
            taken.add(new int[]{start, end});
            out.add(score(text, start, end, date, type));
        }
    }

    private static DateCandidate score(String text, int start, int end, LocalDate date, DocumentType type) {
        int lineStart = text.lastIndexOf('\n', start - 1) + 1;
        int lineEnd = text.indexOf('\n', end);
        if (lineEnd < 0) {
            lineEnd = text.length();
        }
        String sameLine = (text.substring(lineStart, start) + " " + text.substring(end, lineEnd)).toLowerCase(Locale.ROOT);
        String previousLine = "";
        if (lineStart > 0) {
            int prevStart = text.lastIndexOf('\n', lineStart - 2) + 1;
            previousLine = text.substring(prevStart, lineStart - 1).toLowerCase(Locale.ROOT);
        }

        int score = 1;
        String keyword = null;
        List<String> keywords = type.keywords();
        for (int i = 0; i < keywords.size(); i++) {
            String kw = keywords.get(i);
            int specificity = keywords.size() - i;
            int hit = 0;
            if (containsWord(sameLine, kw)) {
                hit = 20 + specificity;
            } else if (containsWord(previousLine, kw)) {
                hit = 10 + specificity;
            }
            if (hit > score) {
                score = hit;
                keyword = kw;
            }
        }
        for (String bad : MISLEADING_LABELS) {
            if (containsWord(sameLine, bad) && (keyword == null || !containsWord(sameLine, keyword))) {
                score -= 5;
                break;
            }
        }
        return new DateCandidate(date, text.substring(start, end).trim(), keyword, score);
    }

    private static boolean containsWord(String haystack, String word) {
        int from = 0;
        while (true) {
            int i = haystack.indexOf(word, from);
            if (i < 0) {
                return false;
            }
            boolean startOk = i == 0 || !Character.isLetter(haystack.charAt(i - 1));
            int after = i + word.length();
            boolean endOk = after >= haystack.length() || !Character.isLetter(haystack.charAt(after));
            if (startOk && endOk) {
                return true;
            }
            from = i + 1;
        }
    }

    private static boolean overlaps(List<int[]> ranges, int start, int end) {
        for (int[] r : ranges) {
            if (start < r[1] && end > r[0]) {
                return true;
            }
        }
        return false;
    }

    /** OCR often reads 0 as O and 1 as l or I when they sit between digits. */
    static String fixCommonOcrMistakes(String text) {
        String s = text.replace('\r', '\n');
        for (int pass = 0; pass < 2; pass++) { // twice, so neighbours like "lO" are both fixed
            // a letter touching a digit, but not part of a real word
            s = s.replaceAll("(?<=\\d)[Oo](?![A-Za-z])|(?<![A-Za-z])[Oo](?=\\d)", "0");
            s = s.replaceAll("(?<=\\d)[lI|](?![A-Za-z])|(?<![A-Za-z])[lI](?=\\d)", "1");
        }
        return s;
    }

    private static LocalDate dayFirstOrMonthFirst(String a, String b, String year) {
        LocalDate dayFirst = date(year, b, a);
        return dayFirst != null ? dayFirst : date(year, a, b);
    }

    private static LocalDate date(String year, String month, String day) {
        try {
            return date(year, Integer.parseInt(month), day);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDate date(String year, int month, String day) {
        try {
            int y = Integer.parseInt(year);
            if (year.length() == 2) {
                y += y < 50 ? 2000 : 1900;
            }
            return LocalDate.of(y, month, Integer.parseInt(day));
        } catch (NumberFormatException | DateTimeException e) {
            return null;
        }
    }

    private static int month(String name) {
        return switch (name.substring(0, 3).toLowerCase(Locale.ROOT)) {
            case "jan" -> 1;
            case "feb" -> 2;
            case "mar" -> 3;
            case "apr" -> 4;
            case "may" -> 5;
            case "jun" -> 6;
            case "jul" -> 7;
            case "aug" -> 8;
            case "sep" -> 9;
            case "oct" -> 10;
            case "nov" -> 11;
            default -> 12;
        };
    }
}
