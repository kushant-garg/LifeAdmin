package com.lifeadmin.service;

import com.lifeadmin.dao.OtpDao;
import com.lifeadmin.mail.MailSendException;
import com.lifeadmin.mail.MailSender;
import com.lifeadmin.model.OtpCode;
import com.lifeadmin.util.Config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Email one-time codes for student sign-up.
 *
 * <ul>
 *   <li>6-digit code from SecureRandom; only its SHA-256 hash is stored</li>
 *   <li>expires after 5 minutes; at most 5 tries; deleted once used</li>
 *   <li>a new code can be requested only after a cooldown (60 s)</li>
 *   <li>the email is sent on a background thread, never the JavaFX thread</li>
 * </ul>
 * Expiry, tries and cooldown can be changed in config.properties.
 */
public class OtpService {

    /** How long a code lives, how many tries it gets, and how long before a resend. */
    public record Settings(Duration expiry, int maxAttempts, Duration resendCooldown) {
        public static Settings from(Config c) {
            return new Settings(Duration.ofMinutes(c.getInt("otp.expiry.minutes", 5)),
                    c.getInt("otp.max.attempts", 5),
                    Duration.ofSeconds(c.getInt("otp.resend.cooldown.seconds", 60)));
        }
    }

    /** After the right code, the student has this long to choose a password. */
    static final Duration SET_PASSWORD_WINDOW = Duration.ofMinutes(15);

    private static final SecureRandom RANDOM = new SecureRandom();

    private final OtpDao otps;
    private final UserService users;
    private final MailSender mail;
    private final Settings settings;
    private final Clock clock;
    private final Executor background;

    public OtpService(OtpDao otps, UserService users, MailSender mail, Settings settings,
                      Clock clock, Executor background) {
        this.otps = otps;
        this.users = users;
        this.mail = mail;
        this.settings = settings;
        this.clock = clock;
        this.background = background;
    }

    public Settings settings() {
        return settings;
    }

    public boolean isDevMode() {
        return mail.isDevMode();
    }

    /**
     * Checks the email and roll number, saves a new code and emails it.
     * Problems with the input are thrown straight away as ValidationException;
     * the returned future completes when the email has been sent (or fails
     * with MailSendException).
     */
    public CompletableFuture<Void> requestSignupCode(String email, String rollNumber) {
        SignupDetails details = users.checkCanSignUp(email, rollNumber);
        LocalDateTime now = LocalDateTime.now(clock);
        otps.deleteExpired(now);

        long wait = secondsUntilResend(details.email());
        if (wait > 0) {
            throw new ValidationException("Please wait " + wait + " seconds before asking for a new code.");
        }

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        otps.save(new OtpCode(details.email(), details.rollNumber(), hash(details.email(), code),
                now.plus(settings.expiry()), 0, now));

        String subject = "Your LifeAdmin sign-up code: " + code;
        String body = "Hi,\n\n"
                + "Your LifeAdmin sign-up code is: " + code + "\n\n"
                + "It expires in " + settings.expiry().toMinutes() + " minutes. "
                + "If you didn't try to sign up, you can ignore this email.\n\n"
                + "LifeAdmin";
        return CompletableFuture.runAsync(() -> {
            try {
                mail.send(details.email(), subject, body);
            } catch (MailSendException e) {
                otps.clearCooldown(details.email()); // let them try again straight away
                throw e;
            }
        }, background);
    }

    /** Seconds before another code may be requested for this email (0 = now). */
    public long secondsUntilResend(String email) {
        Optional<OtpCode> existing = otps.find(email.trim());
        if (existing.isEmpty()) {
            return 0;
        }
        LocalDateTime allowedAt = existing.get().getLastSentAt().plus(settings.resendCooldown());
        long millis = Duration.between(LocalDateTime.now(clock), allowedAt).toMillis();
        return millis <= 0 ? 0 : (millis + 999) / 1000; // round up to whole seconds
    }

    /**
     * Checks a code. On success the stored code is deleted and the returned
     * proof can be used once to create the account.
     *
     * @throws ValidationException with a clear message if the code is wrong, expired or used up
     */
    public VerifiedSignup verifySignupCode(String email, String code) {
        String cleanEmail = email == null ? "" : email.trim().toLowerCase();
        String cleanCode = code == null ? "" : code.replaceAll("\\s", "");
        if (!cleanCode.matches("\\d{6}")) {
            throw new ValidationException("Enter the 6-digit code from the email.");
        }
        OtpCode otp = otps.find(cleanEmail).orElseThrow(() ->
                new ValidationException("There's no active code for this email. Ask for a new code."));
        LocalDateTime now = LocalDateTime.now(clock);

        if (now.isAfter(otp.getExpiresAt())) {
            otps.delete(cleanEmail);
            throw new ValidationException("This code has expired. Ask for a new one.");
        }
        if (otp.getAttempts() >= settings.maxAttempts()) {
            otps.delete(cleanEmail);
            throw new ValidationException("Too many wrong tries. Ask for a new code.");
        }
        boolean matches = MessageDigest.isEqual(
                hash(cleanEmail, cleanCode).getBytes(StandardCharsets.US_ASCII),
                otp.getCodeHash().getBytes(StandardCharsets.US_ASCII));
        if (!matches) {
            otps.incrementAttempts(cleanEmail);
            int left = settings.maxAttempts() - otp.getAttempts() - 1;
            if (left <= 0) {
                otps.delete(cleanEmail);
                throw new ValidationException("Too many wrong tries. Ask for a new code.");
            }
            throw new ValidationException("That code isn't right. " + left + (left == 1 ? " try" : " tries") + " left.");
        }

        otps.delete(cleanEmail); // a code works only once
        return new VerifiedSignup(otp.getEmail().toLowerCase(), otp.getRollNumber(), now.plus(SET_PASSWORD_WINDOW));
    }

    /** SHA-256 of email + code, as hex. The email is mixed in so equal codes give different hashes. */
    static String hash(String email, String code) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] digest = sha.digest((email.toLowerCase() + ":" + code).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    /** Cleaned-up sign-up input, after the checks in UserService. */
    public record SignupDetails(String email, String rollNumber) {
    }
}
