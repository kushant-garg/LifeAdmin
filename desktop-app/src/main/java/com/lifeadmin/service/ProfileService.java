package com.lifeadmin.service;

import com.lifeadmin.dao.ProfileDao;
import com.lifeadmin.model.Role;
import com.lifeadmin.model.RollCheck;
import com.lifeadmin.model.StudentProfile;
import com.lifeadmin.model.User;
import com.lifeadmin.ocr.DocumentImages;
import com.lifeadmin.ocr.OcrEngine;
import com.lifeadmin.util.FileCheck;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The logged-in student's own profile: details, photo and college ID card.
 * Every method works only on the current STUDENT's profile, and uploaded
 * files go into that student's private folder under a random name.
 */
public class ProfileService {

    public static final int MAX_NAME_LENGTH = 80;
    public static final int MAX_HOSTEL_LENGTH = 40;

    private final ProfileDao dao;
    private final Session session;
    private final OcrEngine ocr;
    private final Path uploadsDir;
    private final Clock clock;

    public ProfileService(ProfileDao dao, Session session, OcrEngine ocr, Path uploadsDir, Clock clock) {
        this.dao = dao;
        this.session = session;
        this.ocr = ocr;
        this.uploadsDir = uploadsDir;
        this.clock = clock;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    private User me() {
        return session.require(Role.STUDENT);
    }

    /** The current student's profile (an empty one if they haven't filled it in yet). */
    public StudentProfile myProfile() {
        long id = me().getId();
        return dao.find(id).orElseGet(() -> new StudentProfile(id));
    }

    public StudentProfile saveDetails(String fullName, String hostel, LocalDate messFrom, LocalDate messTo) {
        String name = fullName == null ? "" : fullName.trim().replaceAll("\\s+", " ");
        String hall = hostel == null ? "" : hostel.trim();
        if (name.isEmpty()) {
            throw new ValidationException("Enter your full name.");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new ValidationException("Your name can be at most " + MAX_NAME_LENGTH + " characters.");
        }
        if (hall.length() > MAX_HOSTEL_LENGTH) {
            throw new ValidationException("The hostel name can be at most " + MAX_HOSTEL_LENGTH + " characters.");
        }
        if ((messFrom == null) != (messTo == null)) {
            throw new ValidationException("Enter both mess card dates, or leave both empty.");
        }
        if (messFrom != null && messTo.isBefore(messFrom)) {
            throw new ValidationException("The mess card end date is before its start date.");
        }
        StudentProfile p = myProfile();
        p.setFullName(name);
        p.setHostel(hall.isEmpty() ? null : hall);
        p.setMessValidFrom(messFrom);
        p.setMessValidTo(messTo);
        return save(p);
    }

    /** Stores a new profile photo (PNG or JPG, up to 5 MB) and removes the old one. */
    public StudentProfile uploadPhoto(Path file) {
        FileCheck.Kind kind = FileCheck.check(file, EnumSet.of(FileCheck.Kind.PNG, FileCheck.Kind.JPG));
        StudentProfile p = myProfile();
        Path old = p.getPhotoPath();
        p.setPhotoPath(storeCopy(file, "photo", kind, p.getUserId()));
        save(p);
        deleteQuietly(old);
        return p;
    }

    /**
     * Stores the college ID card (PNG, JPG or PDF, up to 5 MB), replacing any
     * earlier one. The roll-number check is run separately with
     * {@link #readRollNumber} because OCR is slow.
     */
    public StudentProfile uploadIdCard(Path file) {
        FileCheck.Kind kind = FileCheck.check(file, EnumSet.allOf(FileCheck.Kind.class));
        StudentProfile p = myProfile();
        Path old = p.getIdCardPath();
        Path stored = storeCopy(file, "idcard", kind, p.getUserId());
        p.setIdCardPath(stored);
        p.setIdCardName(file.getFileName().toString());
        try {
            p.setIdCardSize(Files.size(stored));
        } catch (IOException e) {
            p.setIdCardSize(0);
        }
        p.setIdCardUploadedAt(LocalDateTime.now(clock));
        p.setIdCardRollCheck(null);
        save(p);
        deleteQuietly(old);
        return p;
    }

    /**
     * Reads the ID card with OCR and compares it with the student's roll
     * number. Slow, and touches no database, so it can run on its own thread.
     * Never throws: if OCR fails the answer is NOT_FOUND.
     */
    public RollCheck readRollNumber(Path storedCard) {
        String roll = me().getRollNumber();
        try {
            String text = ocr.read(DocumentImages.load(storedCard), null);
            return compareRoll(text, roll);
        } catch (Exception | Error e) {
            return RollCheck.NOT_FOUND;
        }
    }

    /** Saves the OCR result, but only if that card is still the current one. */
    public StudentProfile saveRollCheck(Path card, RollCheck result) {
        StudentProfile p = myProfile();
        if (Objects.equals(p.getIdCardPath(), card)) {
            p.setIdCardRollCheck(result);
            save(p);
        }
        return p;
    }

    /** Called when the ID card is removed, so any QR already shown stops working. */
    private java.util.function.LongConsumer onIdCardRemoved = id -> { };

    public void setOnIdCardRemoved(java.util.function.LongConsumer hook) {
        this.onIdCardRemoved = hook;
    }

    /** Deletes the ID card. The QR is locked again, and any QR already issued stops working. */
    public StudentProfile removeIdCard() {
        StudentProfile p = myProfile();
        onIdCardRemoved.accept(p.getUserId());
        Path old = p.getIdCardPath();
        p.setIdCardPath(null);
        p.setIdCardName(null);
        p.setIdCardSize(0);
        p.setIdCardUploadedAt(null);
        p.setIdCardRollCheck(null);
        save(p);
        deleteQuietly(old);
        return p;
    }

    /** Called before a QR is made: the ID card must be uploaded first. */
    public StudentProfile requireReadyForQr() {
        StudentProfile p = myProfile();
        if (!p.hasIdCard() || !Files.isRegularFile(p.getIdCardPath())) {
            throw new ValidationException("Upload your college ID card on My profile before generating a QR.");
        }
        return p;
    }

    // ------------------------------------------------------------ helpers

    /** Looks for the roll number in OCR text, allowing for spaces and common OCR mix-ups. */
    public static RollCheck compareRoll(String text, String roll) {
        if (text == null || roll == null) {
            return RollCheck.NOT_FOUND;
        }
        String cleaned = DateExtractor.fixCommonOcrMistakes(text).toUpperCase(Locale.ROOT);
        String squashed = cleaned.replaceAll("[\\s\\-]", "");
        if (squashed.contains(roll.toUpperCase(Locale.ROOT))) {
            return RollCheck.MATCH;
        }
        // Numeric roll numbers: also try reading O as 0 and I/L/| as 1 everywhere (OCR often mixes them up,
        // e.g. "1O22O3OO1").
        if (roll.matches("\\d+")) {
            String asDigits = squashed.replace('O', '0').replace('I', '1').replace('L', '1').replace('|', '1');
            if (asDigits.contains(roll)) {
                return RollCheck.MATCH;
            }
        }
        // Something that looks like another roll number (same length, mostly digits) = mismatch.
        Matcher m = Pattern.compile("\\b[A-Z0-9]{" + Math.max(5, roll.length() - 1) + "," + (roll.length() + 1) + "}\\b")
                .matcher(cleaned);
        while (m.find()) {
            long digits = m.group().chars().filter(Character::isDigit).count();
            if (digits >= roll.length() - 2 && digits >= 5) {
                return RollCheck.MISMATCH;
            }
        }
        return RollCheck.NOT_FOUND;
    }

    private StudentProfile save(StudentProfile p) {
        p.setUpdatedAt(LocalDateTime.now(clock));
        dao.save(p);
        return p;
    }

    /** Copies into uploads/<userId>/<prefix>-<random>.<ext>; the original file is not touched. */
    private Path storeCopy(Path source, String prefix, FileCheck.Kind kind, long userId) {
        Path folder = uploadsDir.resolve(String.valueOf(userId));
        Path target = folder.resolve(prefix + "-" + UUID.randomUUID() + "." + kind.extension());
        try {
            Files.createDirectories(folder);
            Files.copy(source, target);
            return target;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save " + source.getFileName(), e);
        }
    }

    private static void deleteQuietly(Path p) {
        if (p == null) {
            return;
        }
        try {
            Files.deleteIfExists(p);
        } catch (IOException ignored) {
            // A leftover file is harmless; nothing points to it any more.
        }
    }
}
