package com.lifeadmin.service;

import com.lifeadmin.dao.ProfileDao;
import com.lifeadmin.dao.QrDao;
import com.lifeadmin.dao.UserDao;
import com.lifeadmin.model.Role;
import com.lifeadmin.model.RollCheck;
import com.lifeadmin.model.StudentProfile;
import com.lifeadmin.model.User;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * What a guard's scan resolves to. Only AUTHORITY accounts may scan. A
 * student's identity is shown only for a VALID code; expired, replaced or
 * unknown codes reveal nothing about anyone. Chores and private documents
 * are never part of the result.
 */
public class ScanService {

    /** The verdict shown in big letters on the scan screen. */
    public enum Status {
        VALID("Valid", true),
        EXPIRED("Expired", false),
        REPLACED("Replaced by a newer QR", false),
        UNKNOWN("Not recognised", false),
        NOT_LIFEADMIN("Not a LifeAdmin QR", false),
        NO_ID_CARD("No ID card on file", false);

        private final String label;
        private final boolean ok;

        Status(String label, boolean ok) {
            this.label = label;
            this.ok = ok;
        }

        public String label() {
            return label;
        }

        public boolean ok() {
            return ok;
        }
    }

    /** Identity details shown to the guard (only for a valid code). */
    public record StudentInfo(long userId, String fullName, String rollNumber, String email, String hostel,
                              StudentProfile.MessStatus messStatus, LocalDate messValidTo, Path photo,
                              Path idCard, RollCheck rollCheck) {
    }

    /** The outcome of one scan. {@code student} is null unless the status is VALID. */
    public record ScanResult(Status status, String message, StudentInfo student, Long studentId,
                             LocalDateTime scannedAt) {
    }

    /** Called after every scan; Phase 7 uses it to write the scan log. */
    public interface ScanListener {
        void scanned(User scanner, ScanResult result);
    }

    private final QrService qr;
    private final UserDao users;
    private final ProfileDao profiles;
    private final Session session;
    private final Clock clock;
    private ScanListener listener = (u, r) -> { };

    public ScanService(QrService qr, UserDao users, ProfileDao profiles, Session session, Clock clock) {
        this.qr = qr;
        this.users = users;
        this.profiles = profiles;
        this.session = session;
        this.clock = clock;
    }

    public void setListener(ScanListener listener) {
        this.listener = listener == null ? (u, r) -> { } : listener;
    }

    /** Checks whatever was scanned, typed or read from an image. */
    public ScanResult verify(String scanned) {
        User guard = session.require(Role.AUTHORITY); // students (and logged-out users) can't scan
        ScanResult result = check(scanned);
        listener.scanned(guard, result);
        return result;
    }

    private ScanResult check(String scanned) {
        LocalDateTime now = LocalDateTime.now(clock);
        Optional<String> token = QrService.extractToken(scanned);
        if (token.isEmpty()) {
            return fail(Status.NOT_LIFEADMIN, "This isn't a LifeAdmin campus QR.", null, now);
        }
        Optional<QrDao.QrRecord> rec = qr.lookup(token.get());
        if (rec.isEmpty()) {
            return fail(Status.UNKNOWN, "This code was never issued. It may be fake.", null, now);
        }
        QrDao.QrRecord r = rec.get();
        if (r.revoked()) {
            return fail(Status.REPLACED, "The student has made a newer QR (or removed their ID card). Ask them to show the current one.",
                    r.userId(), now);
        }
        if (now.isAfter(r.expiresAt())) {
            return fail(Status.EXPIRED, "This QR has expired. Ask the student to open a fresh one.", r.userId(), now);
        }
        Optional<User> student = users.findById(r.userId()).filter(User::isStudent);
        if (student.isEmpty()) {
            return fail(Status.UNKNOWN, "This code doesn't belong to a student account.", r.userId(), now);
        }
        StudentProfile p = profiles.find(r.userId()).orElseGet(() -> new StudentProfile(r.userId()));
        if (!p.hasIdCard() || !Files.isRegularFile(p.getIdCardPath())) {
            return fail(Status.NO_ID_CARD, "The student has no ID card on file.", r.userId(), now);
        }
        User s = student.get();
        StudentInfo info = new StudentInfo(s.getId(), p.getFullName(), s.getRollNumber(), s.getEmail(), p.getHostel(),
                p.messStatus(now.toLocalDate()), p.getMessValidTo(), p.getPhotoPath(), p.getIdCardPath(),
                p.getIdCardRollCheck());
        String msg = p.getIdCardRollCheck() == RollCheck.MISMATCH
                ? "Valid QR, but the roll number on the uploaded ID card didn't match. Check the card in person."
                : "Valid QR. Compare the photo and ID card with the person in front of you.";
        return new ScanResult(Status.VALID, msg, info, s.getId(), now);
    }

    private static ScanResult fail(Status status, String message, Long studentId, LocalDateTime now) {
        return new ScanResult(status, message, null, studentId, now);
    }
}
