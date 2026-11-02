package com.lifeadmin;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Runs Tesseract OCR on an image and returns the recognized text. */
public class DocumentScanner {
    private static final String TESSERACT_NOT_FOUND = "Tesseract OCR is not installed or could not be found. Install Tesseract, then restart LifeAdmin. If it is already installed, add its folder to PATH or set the LIFEADMIN_TESSERACT environment variable to the full path of tesseract.exe.";
    private static final Pattern DATE = Pattern.compile(
            "(?i)\\b(\\d{1,2}[./-]\\d{1,2}[./-]\\d{2,4}|\\d{4}-\\d{1,2}-\\d{1,2}|"
                    + "\\d{1,2}\\s+[A-Z]{3,9}\\s+\\d{2,4}|[A-Z]{3,9}\\s+\\d{1,2},?\\s+\\d{2,4}|"
                    + "[A-Z]{3,9}\\s+\\d{4}|\\d{1,2}[/-]\\d{2,4})\\b");

    public String scan(Path imagePath) throws IOException, InterruptedException {
        if (!Files.isRegularFile(imagePath)) {
            throw new IOException("The selected document could not be found.");
        }

        String executable = findTesseract();
        Process process;
        try {
            process = new ProcessBuilder(executable, imagePath.toAbsolutePath().toString(), "stdout", "-l", "eng")
                    .redirectErrorStream(true)
                    .start();
        } catch (IOException e) {
            throw new IOException(TESSERACT_NOT_FOUND, e);
        }

        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append(System.lineSeparator());
            }
        }

        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new IOException("Tesseract could not scan this file. Make sure it is a supported image (PNG, JPG, or TIFF).\n" + output);
        }
        return output.toString().trim();
    }

    private String findTesseract() throws IOException {
        String configured = System.getenv("LIFEADMIN_TESSERACT");
        if (configured == null || configured.isBlank()) configured = System.getProperty("lifeadmin.tesseract");
        if (configured != null && !configured.isBlank()) {
            Path path = Paths.get(configured.trim());
            if (Files.isRegularFile(path)) return path.toAbsolutePath().toString();
            throw new IOException("The configured Tesseract executable was not found: " + path);
        }

        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows")) return "tesseract";
        for (String candidate : new String[] {
                System.getenv("ProgramFiles") == null ? "" : System.getenv("ProgramFiles") + "\\Tesseract-OCR\\tesseract.exe",
                System.getenv("ProgramFiles(x86)") == null ? "" : System.getenv("ProgramFiles(x86)") + "\\Tesseract-OCR\\tesseract.exe",
                "C:\\Program Files\\Tesseract-OCR\\tesseract.exe",
                "C:\\Program Files (x86)\\Tesseract-OCR\\tesseract.exe"
        }) {
            if (!candidate.isBlank() && Files.isRegularFile(Paths.get(candidate))) return candidate;
        }
        // Let Windows resolve an executable installed on PATH.
        return "tesseract";
    }

    /** Finds a date only on a line that labels it as an expiry or payment date. */
    public Optional<LocalDate> findRelevantDate(String text, String documentType) {
        String type = documentType == null ? "" : documentType.toLowerCase(Locale.ROOT);
        String labels = type.contains("loan") || type.contains("emi")
                ? "due|payment\\s*date|next\\s+install?ment"
                : "expir?y|expir(?:es|ation)|valid(?:ity)?\\s*(?:until|through|thru|till|to|upto|up\\s+to)?|valid\\s+through";

        String[] lines = text.split("\\R");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (!line.toLowerCase(Locale.ROOT).matches(".*\\b(" + labels + ")\\b.*")) continue;
            // OCR often puts a label and its value on adjacent lines in cards and forms.
            for (int nearby = i; nearby <= Math.min(i + 1, lines.length - 1); nearby++) {
                Matcher matcher = DATE.matcher(lines[nearby]);
                if (!matcher.find()) continue;
                Optional<LocalDate> parsed = parseDate(matcher.group(1), type.contains("credit card"));
                if (parsed.isPresent()) return parsed;
            }
        }
        return Optional.empty();
    }

    /** Hides long digit runs before any credit-card OCR text is shown in the UI. */
    public String redactCardNumbers(String text) {
        return text.replaceAll("(?<!\\d)(?:\\d[ -]?){12,18}\\d(?!\\d)", "[card number hidden]");
    }

    private Optional<LocalDate> parseDate(String value, boolean creditCard) {
        String normalized = value.replace(',', ' ').replaceAll("\\s+", " ").trim();
        if (normalized.matches("\\d{1,2}[/-]\\d{2,4}")) {
            String[] parts = normalized.split("[/-]");
            int month = Integer.parseInt(parts[0]);
            int year = Integer.parseInt(parts[1]);
            if (year < 100) year += 2000;
            if (month >= 1 && month <= 12) {
                return Optional.of(LocalDate.of(year, month, 1).with(TemporalAdjusters.lastDayOfMonth()));
            }
            return Optional.empty();
        }

        DateTimeFormatter[] formats = {
                DateTimeFormatter.ofPattern("d/M/uuuu"), DateTimeFormatter.ofPattern("M/d/uuuu"),
                DateTimeFormatter.ofPattern("d-M-uuuu"), DateTimeFormatter.ofPattern("d.M.uuuu"),
                DateTimeFormatter.ofPattern("uuuu-M-d"), DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH),
                DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.ENGLISH),
                DateTimeFormatter.ofPattern("MMM d uuuu", Locale.ENGLISH),
                DateTimeFormatter.ofPattern("MMMM d uuuu", Locale.ENGLISH),
                DateTimeFormatter.ofPattern("d/M/yy"), DateTimeFormatter.ofPattern("M/d/yy")
        };
        for (DateTimeFormatter format : formats) {
            try {
                return Optional.of(LocalDate.parse(normalized, format));
            } catch (DateTimeParseException ignored) {
                // Try the next common date format.
            }
        }
        // Many government documents show only a month and year for expiry.
        Matcher monthYear = Pattern.compile("(?i)^([A-Z]{3,9})\\s+(\\d{4})$").matcher(normalized);
        if (monthYear.matches()) {
            for (String pattern : new String[] {"MMM", "MMMM"}) {
                try {
                    Month month = Month.from(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH).parse(monthYear.group(1)));
                    return Optional.of(LocalDate.of(Integer.parseInt(monthYear.group(2)), month, 1)
                            .with(TemporalAdjusters.lastDayOfMonth()));
                } catch (DateTimeParseException | NumberFormatException ignored) {
                    // Try the full or abbreviated month name.
                }
            }
        }
        return Optional.empty();
    }
}
