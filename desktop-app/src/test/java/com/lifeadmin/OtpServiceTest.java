package com.lifeadmin;

import com.lifeadmin.dao.ChoreDao;
import com.lifeadmin.dao.Database;
import com.lifeadmin.dao.OtpDao;
import com.lifeadmin.dao.UserDao;
import com.lifeadmin.mail.DevMailSender;
import com.lifeadmin.mail.MailSendException;
import com.lifeadmin.model.OtpCode;
import com.lifeadmin.model.User;
import com.lifeadmin.service.OtpService;
import com.lifeadmin.service.UserService;
import com.lifeadmin.service.ValidationException;
import com.lifeadmin.service.VerifiedSignup;
import com.lifeadmin.util.Config;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Properties;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OtpServiceTest {

    private static final String EMAIL = "asha@thapar.edu";
    private static final String ROLL = "102203001";

    @TempDir
    Path temp;

    private Database db;
    private MutableClock clock;
    private OtpDao otpDao;
    private UserService users;
    private DevMailSender mail;
    private OtpService otp;

    @BeforeEach
    void setUp() throws Exception {
        db = Database.inMemory();
        clock = new MutableClock(Instant.parse("2026-12-01T10:00:00Z"), ZoneId.of("Asia/Kolkata"));
        otpDao = new OtpDao(db);
        Properties p = new Properties();
        p.setProperty("college.email.domain", "thapar.edu");
        Config config = Config.of(p, temp);
        users = new UserService(new UserDao(db), new ChoreDao(db), config, clock);
        mail = new DevMailSender();
        otp = new OtpService(otpDao, users, mail, OtpService.Settings.from(config), clock, Runnable::run);
    }

    @AfterEach
    void tearDown() throws Exception {
        db.close();
    }

    /** Requests a code and returns it, read from the (fake) email. */
    private String requestCode() {
        otp.requestSignupCode(EMAIL, ROLL).join();
        Matcher m = Pattern.compile("\\b(\\d{6})\\b").matcher(mail.lastMessage().body());
        assertTrue(m.find(), "email must contain a 6-digit code");
        return m.group(1);
    }

    private static String wrong(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }

    @Test
    void fullSignupFlowCreatesVerifiedStudent() {
        String code = requestCode();
        assertEquals(EMAIL, mail.lastMessage().to());

        OtpCode stored = otpDao.find(EMAIL).orElseThrow();
        assertFalse(stored.getCodeHash().contains(code), "only the hash may be stored");
        assertEquals(64, stored.getCodeHash().length(), "SHA-256 hex");
        assertEquals(clock.instant().atZone(clock.getZone()).toLocalDateTime().plusMinutes(5), stored.getExpiresAt());

        VerifiedSignup proof = otp.verifySignupCode(" ASHA@thapar.edu ", code);
        assertTrue(otpDao.find(EMAIL).isEmpty(), "code is deleted after use");

        User student = users.completeSignup(proof, "secret123".toCharArray());
        assertTrue(student.isVerified());
        assertEquals(ROLL, student.getRollNumber());
        assertTrue(users.authenticate(EMAIL, "secret123".toCharArray()).isPresent());
    }

    @Test
    void codeWorksOnlyOnce() {
        String code = requestCode();
        otp.verifySignupCode(EMAIL, code);
        ValidationException e = assertThrows(ValidationException.class, () -> otp.verifySignupCode(EMAIL, code));
        assertTrue(e.getMessage().contains("no active code"));
    }

    @Test
    void wrongCodesCountDownAndLockAfterFiveTries() {
        String code = requestCode();
        for (int left = 4; left >= 1; left--) {
            ValidationException e = assertThrows(ValidationException.class,
                    () -> otp.verifySignupCode(EMAIL, wrong(code)));
            assertTrue(e.getMessage().contains(left + (left == 1 ? " try" : " tries") + " left"), e.getMessage());
        }
        ValidationException last = assertThrows(ValidationException.class, () -> otp.verifySignupCode(EMAIL, wrong(code)));
        assertTrue(last.getMessage().contains("Too many wrong tries"));
        assertTrue(otpDao.find(EMAIL).isEmpty());
        assertThrows(ValidationException.class, () -> otp.verifySignupCode(EMAIL, code), "even the right code is dead now");
    }

    @Test
    void badlyTypedCodeDoesNotUseATry() {
        requestCode();
        assertThrows(ValidationException.class, () -> otp.verifySignupCode(EMAIL, "12ab"));
        assertEquals(0, otpDao.find(EMAIL).orElseThrow().getAttempts());
    }

    @Test
    void codeExpiresAfterFiveMinutes() {
        String code = requestCode();
        clock.advance(Duration.ofMinutes(5).plusSeconds(1));
        ValidationException e = assertThrows(ValidationException.class, () -> otp.verifySignupCode(EMAIL, code));
        assertTrue(e.getMessage().contains("expired"));
        assertTrue(otpDao.find(EMAIL).isEmpty());
    }

    @Test
    void resendHasCooldownAndReplacesTheOldCode() {
        String first = requestCode();
        assertEquals(60, otp.secondsUntilResend(EMAIL));
        ValidationException e = assertThrows(ValidationException.class, () -> otp.requestSignupCode(EMAIL, ROLL));
        assertTrue(e.getMessage().contains("wait 60 seconds"), e.getMessage());

        clock.advance(Duration.ofSeconds(45));
        assertEquals(15, otp.secondsUntilResend(EMAIL));
        clock.advance(Duration.ofSeconds(16));
        assertEquals(0, otp.secondsUntilResend(EMAIL));

        String second = requestCode();
        if (!first.equals(second)) {
            assertThrows(ValidationException.class, () -> otp.verifySignupCode(EMAIL, first), "old code is replaced");
        }
        otp.verifySignupCode(EMAIL, second);
    }

    @Test
    void failedEmailLetsTheStudentRetryStraightAway() {
        OtpService failing = new OtpService(otpDao, users, (to, s, b) -> {
            throw new MailSendException("Couldn't send the email.", null);
        }, otp.settings(), clock, Runnable::run);

        CompletionException e = assertThrows(CompletionException.class,
                () -> failing.requestSignupCode(EMAIL, ROLL).join());
        assertInstanceOf(MailSendException.class, e.getCause());
        assertEquals(0, failing.secondsUntilResend(EMAIL));
    }

    @Test
    void checksInputBeforeSendingAnything() {
        assertThrows(ValidationException.class, () -> otp.requestSignupCode("asha@gmail.com", ROLL));
        assertThrows(ValidationException.class, () -> otp.requestSignupCode(EMAIL, "1"));
        users.createStudent(EMAIL, ROLL, "secret123".toCharArray(), true);
        assertThrows(ValidationException.class, () -> otp.requestSignupCode(EMAIL, "102203999"));
        assertThrows(ValidationException.class, () -> otp.requestSignupCode("ravi@thapar.edu", ROLL));
        assertNull(mail.lastMessage(), "no email may be sent for bad input");
    }

    @Test
    void verifiedProofIsSingleUseAndExpires() {
        VerifiedSignup proof = otp.verifySignupCode(EMAIL, requestCode());
        users.completeSignup(proof, "secret123".toCharArray());
        assertThrows(ValidationException.class, () -> users.completeSignup(proof, "secret123".toCharArray()));

        clock.advance(Duration.ofMinutes(2));
        otp.requestSignupCode("ravi@thapar.edu", "102203002").join();
        Matcher m = Pattern.compile("\\b(\\d{6})\\b").matcher(mail.lastMessage().body());
        assertTrue(m.find());
        VerifiedSignup late = otp.verifySignupCode("ravi@thapar.edu", m.group(1));
        clock.advance(Duration.ofMinutes(16));
        assertThrows(ValidationException.class, () -> users.completeSignup(late, "secret123".toCharArray()));
    }

    @Test
    void weakPasswordAtTheEndKeepsTheProofUsable() {
        VerifiedSignup proof = otp.verifySignupCode(EMAIL, requestCode());
        assertThrows(ValidationException.class, () -> users.completeSignup(proof, "short".toCharArray()));
        assertTrue(users.completeSignup(proof, "better123".toCharArray()).isVerified());
    }

    @Test
    void firstRealSignupTakesOverThePhaseOnePlaceholdersChores() {
        UserDao userDao = new UserDao(db);
        ChoreDao choreDao = new ChoreDao(db);
        User placeholder = userDao.insert(new User(UserService.LOCAL_STUDENT_EMAIL_PREFIX + "thapar.edu",
                "LOCAL00000", "Local student", "x", com.lifeadmin.model.Role.STUDENT, false));
        choreDao.insert(new com.lifeadmin.model.Chore("Old chore", java.time.LocalDate.now()), placeholder.getId());

        User real = users.completeSignup(otp.verifySignupCode(EMAIL, requestCode()), "secret123".toCharArray());

        assertEquals(1, choreDao.findAll(real.getId()).size());
        assertTrue(userDao.findById(placeholder.getId()).isEmpty(), "placeholder account is removed");
    }

    @Test
    void emailIsSentOnABackgroundThread() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor(r -> new Thread(r, "mail-sender"));
        AtomicReference<String> sendingThread = new AtomicReference<>();
        OtpService async = new OtpService(otpDao, users, (to, s, b) ->
                sendingThread.set(Thread.currentThread().getName()), otp.settings(), clock, pool);
        async.requestSignupCode(EMAIL, ROLL).get(5, TimeUnit.SECONDS);
        pool.shutdown();
        assertEquals("mail-sender", sendingThread.get());
        assertNotEquals(Thread.currentThread().getName(), sendingThread.get());
    }
}
