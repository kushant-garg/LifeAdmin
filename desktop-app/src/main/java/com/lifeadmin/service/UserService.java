package com.lifeadmin.service;

import com.lifeadmin.dao.ChoreDao;
import com.lifeadmin.dao.UserDao;
import com.lifeadmin.model.Role;
import com.lifeadmin.model.User;
import com.lifeadmin.util.Config;
import com.lifeadmin.util.PasswordHasher;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Account rules: creating students, seeding authority accounts, checking passwords. */
public class UserService {

    public static final int MIN_PASSWORD_LENGTH = 8;
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern ROLL_NUMBER = Pattern.compile("^[A-Za-z0-9]{5,15}$");

    /** Placeholder student created by the Phase 1 build; replaced by the first real sign-up. */
    public static final String LOCAL_STUDENT_EMAIL_PREFIX = "local.student@";

    private final UserDao users;
    private final ChoreDao chores;
    private final Config config;
    private final Clock clock;

    public UserService(UserDao users, ChoreDao chores, Config config, Clock clock) {
        this.users = users;
        this.chores = chores;
        this.config = config;
        this.clock = clock;
    }

    /** Creates any authority accounts listed in config.properties that don't exist yet. */
    public int seedAuthorities() {
        int created = 0;
        for (Config.SeedAccount seed : config.authoritySeeds()) {
            if (users.findByEmail(seed.email()).isPresent()) {
                continue;
            }
            User u = new User(seed.email().trim().toLowerCase(Locale.ROOT), null, seed.name(),
                    PasswordHasher.hash(seed.password().toCharArray()), Role.AUTHORITY, true);
            u.setCreatedAt(LocalDateTime.now(clock));
            users.insert(u);
            created++;
        }
        return created;
    }

    /**
     * Creates a student account. The first student on this PC also takes over
     * chores created before accounts existed. (Phase 2 puts email OTP
     * verification in front of this.)
     */
    public User createStudent(String email, String rollNumber, char[] password, boolean verified) {
        String cleanEmail = checkCollegeEmail(email);
        String cleanRoll = checkRollNumber(rollNumber);
        checkPassword(password);
        if (users.findByEmail(cleanEmail).isPresent()) {
            throw new ValidationException("An account with this email already exists.");
        }
        if (users.findByRollNumber(cleanRoll).isPresent()) {
            throw new ValidationException("An account with this roll number already exists.");
        }
        boolean firstStudent = users.countByRole(Role.STUDENT) == 0;
        User u = new User(cleanEmail, cleanRoll, null, PasswordHasher.hash(password), Role.STUDENT, verified);
        u.setCreatedAt(LocalDateTime.now(clock));
        users.insert(u);
        if (firstStudent) {
            chores.claimUnowned(u.getId());
        }
        return u;
    }

    /**
     * Checks sign-up input before a code is emailed: college email, roll
     * number format, and that neither is already registered.
     */
    public OtpService.SignupDetails checkCanSignUp(String email, String rollNumber) {
        String cleanEmail = checkCollegeEmail(email);
        String cleanRoll = checkRollNumber(rollNumber);
        if (users.findByEmail(cleanEmail).isPresent()) {
            throw new ValidationException("An account with this email already exists. Log in instead.");
        }
        if (users.findByRollNumber(cleanRoll).isPresent()) {
            throw new ValidationException("An account with this roll number already exists.");
        }
        return new OtpService.SignupDetails(cleanEmail, cleanRoll);
    }

    /**
     * Last sign-up step: after the email code was verified, create the
     * (verified) student account with the chosen password.
     */
    public User completeSignup(VerifiedSignup proof, char[] password) {
        if (proof == null || proof.isUsed()) {
            throw new ValidationException("Please verify your email first.");
        }
        if (LocalDateTime.now(clock).isAfter(proof.validUntil())) {
            throw new ValidationException("Too much time has passed since you verified your email. Please sign up again.");
        }
        User created = createStudent(proof.email(), proof.rollNumber(), password, true);
        proof.markUsed();
        adoptLocalPlaceholder(created);
        return created;
    }

    /**
     * The Phase 1 build signed in as a "local student" placeholder. The first
     * real student to sign up on this PC takes over its chores, and the
     * placeholder account is removed.
     */
    private void adoptLocalPlaceholder(User newStudent) {
        users.findByEmail(LOCAL_STUDENT_EMAIL_PREFIX + config.collegeDomain()).ifPresent(placeholder -> {
            chores.transferAll(placeholder.getId(), newStudent.getId());
            users.delete(placeholder.getId());
        });
    }

    /**
     * Logs in. Wrong email and wrong password give the same message, so
     * nobody can find out which emails have accounts.
     */
    public User login(String email, char[] password) {
        return authenticate(email, password)
                .filter(User::isVerified)
                .orElseThrow(() -> new ValidationException("Wrong email or password."));
    }

    /** The user with this email and password, or empty. Takes about the same time either way. */
    public Optional<User> authenticate(String email, char[] password) {
        Optional<User> found = users.findByEmail(email == null ? "" : email.trim());
        if (found.isEmpty()) {
            PasswordHasher.verify(password, DUMMY_HASH); // same work as a real check
            return Optional.empty();
        }
        return PasswordHasher.verify(password, found.get().getPasswordHash()) ? found : Optional.empty();
    }

    // ------------------------------------------------------------ validation

    public String checkCollegeEmail(String email) {
        String e = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(e).matches()) {
            throw new ValidationException("Enter a valid email address.");
        }
        if (!e.endsWith("@" + config.collegeDomain())) {
            throw new ValidationException("Use your college email ending in @" + config.collegeDomain() + ".");
        }
        return e;
    }

    public static String checkRollNumber(String roll) {
        String r = roll == null ? "" : roll.trim().toUpperCase(Locale.ROOT);
        if (!ROLL_NUMBER.matcher(r).matches()) {
            throw new ValidationException("Enter your roll number (5 to 15 letters or digits).");
        }
        return r;
    }

    public static void checkPassword(char[] password) {
        if (password == null || password.length < MIN_PASSWORD_LENGTH) {
            throw new ValidationException("Use a password of at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (char c : password) {
            hasLetter |= Character.isLetter(c);
            hasDigit |= Character.isDigit(c);
        }
        if (!hasLetter || !hasDigit) {
            throw new ValidationException("Use at least one letter and one number in the password.");
        }
    }

    /** Wipes a password from memory once it has been used. */
    public static void wipe(char[] password) {
        if (password != null) {
            Arrays.fill(password, '\0');
        }
    }

    private static final String DUMMY_HASH = PasswordHasher.unusableHash();
}
