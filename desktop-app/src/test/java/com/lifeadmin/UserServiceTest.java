package com.lifeadmin;

import com.lifeadmin.dao.ChoreDao;
import com.lifeadmin.dao.Database;
import com.lifeadmin.dao.UserDao;
import com.lifeadmin.model.Chore;
import com.lifeadmin.model.Role;
import com.lifeadmin.model.User;
import com.lifeadmin.service.UserService;
import com.lifeadmin.service.ValidationException;
import com.lifeadmin.util.Config;
import com.lifeadmin.util.PasswordHasher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserServiceTest {

    @TempDir
    Path temp;

    private Database db;
    private UserDao users;
    private ChoreDao choreDao;
    private UserService service;

    @BeforeEach
    void setUp() throws Exception {
        db = Database.inMemory();
        users = new UserDao(db);
        choreDao = new ChoreDao(db);
        Properties p = new Properties();
        p.setProperty("college.email.domain", "thapar.edu");
        p.setProperty("authority.1.email", "guard@thapar.edu");
        p.setProperty("authority.1.password", "Gate-pass-123");
        p.setProperty("authority.1.name", "Main Gate");
        p.setProperty("authority.2.email", "warden@thapar.edu");
        p.setProperty("authority.2.password", "Warden-pass-456");
        service = new UserService(users, choreDao, Config.of(p, temp), Clock.systemDefaultZone());
    }

    @AfterEach
    void tearDown() throws Exception {
        db.close();
    }

    @Test
    void seedsAuthoritiesOnceWithHashedPasswords() {
        assertEquals(2, service.seedAuthorities());
        assertEquals(0, service.seedAuthorities(), "running again must not duplicate");

        User guard = users.findByEmail("GUARD@thapar.edu").orElseThrow();
        assertEquals(Role.AUTHORITY, guard.getRole());
        assertEquals("Main Gate", guard.getName());
        assertTrue(guard.isVerified());
        assertFalse(guard.getPasswordHash().contains("Gate-pass-123"), "password must not be stored as text");
        assertTrue(service.authenticate("guard@thapar.edu", "Gate-pass-123".toCharArray()).isPresent());
        assertTrue(service.authenticate("guard@thapar.edu", "wrong-pass-1".toCharArray()).isEmpty());
        assertTrue(service.authenticate("nobody@thapar.edu", "Gate-pass-123".toCharArray()).isEmpty());
    }

    @Test
    void createsStudentWithCollegeEmailOnly() {
        User s = service.createStudent(" Asha@Thapar.edu ", "102203001", "secret123".toCharArray(), true);
        assertEquals("asha@thapar.edu", s.getEmail());
        assertEquals(Role.STUDENT, s.getRole());
        assertTrue(service.authenticate("asha@thapar.edu", "secret123".toCharArray()).isPresent());

        assertThrows(ValidationException.class,
                () -> service.createStudent("asha@gmail.com", "102203009", "secret123".toCharArray(), true));
        assertThrows(ValidationException.class,
                () -> service.createStudent("not-an-email", "102203009", "secret123".toCharArray(), true));
    }

    @Test
    void rejectsDuplicatesAndWeakPasswords() {
        service.createStudent("asha@thapar.edu", "102203001", "secret123".toCharArray(), true);
        assertThrows(ValidationException.class,
                () -> service.createStudent("asha@thapar.edu", "102203002", "secret123".toCharArray(), true));
        assertThrows(ValidationException.class,
                () -> service.createStudent("ravi@thapar.edu", "102203001", "secret123".toCharArray(), true));
        assertThrows(ValidationException.class,
                () -> service.createStudent("ravi@thapar.edu", "102203002", "short1".toCharArray(), true));
        assertThrows(ValidationException.class,
                () -> service.createStudent("ravi@thapar.edu", "102203002", "onlyletters".toCharArray(), true));
        assertThrows(ValidationException.class,
                () -> service.createStudent("ravi@thapar.edu", "12", "secret123".toCharArray(), true));
    }

    @Test
    void firstStudentClaimsChoresFromBeforeAccountsExisted() throws Exception {
        // A database made by the old version: chores table with no user_id column.
        Path file = temp.resolve("old.db");
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + file);
             Statement st = c.createStatement()) {
            st.execute("""
                    CREATE TABLE chores (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL,
                      description TEXT NOT NULL DEFAULT '', category TEXT NOT NULL DEFAULT 'General',
                      due_date TEXT NOT NULL, status TEXT NOT NULL, recurrence TEXT NOT NULL DEFAULT 'NONE',
                      created_at TEXT NOT NULL, completed_at TEXT)""");
            st.execute("INSERT INTO chores (title, due_date, status, created_at) "
                    + "VALUES ('Old chore', '2026-12-05', 'PENDING', '2026-11-01T10:00')");
        }

        try (Database upgraded = Database.open(file)) {
            UserService svc = new UserService(new UserDao(upgraded), new ChoreDao(upgraded),
                    Config.of(new Properties(), temp), Clock.systemDefaultZone());
            User first = svc.createStudent("asha@thapar.edu", "102203001", "secret123".toCharArray(), true);
            User second = svc.createStudent("ravi@thapar.edu", "102203002", "secret123".toCharArray(), true);

            ChoreDao dao = new ChoreDao(upgraded);
            assertEquals(1, dao.findAll(first.getId()).size());
            assertEquals("Old chore", dao.findAll(first.getId()).get(0).getTitle());
            assertTrue(dao.findAll(second.getId()).isEmpty());
        }
        assertTrue(Files.exists(file));
    }

    @Test
    void loginGivesTheSameMessageForWrongEmailAndWrongPassword() {
        service.seedAuthorities();
        service.createStudent("asha@thapar.edu", "102203001", "secret123".toCharArray(), true);

        assertEquals(Role.STUDENT, service.login("Asha@thapar.edu", "secret123".toCharArray()).getRole());
        assertEquals(Role.AUTHORITY, service.login("guard@thapar.edu", "Gate-pass-123".toCharArray()).getRole());
        ValidationException wrongPw = assertThrows(ValidationException.class,
                () -> service.login("asha@thapar.edu", "nope12345".toCharArray()));
        ValidationException noUser = assertThrows(ValidationException.class,
                () -> service.login("ghost@thapar.edu", "secret123".toCharArray()));
        assertEquals("Wrong email or password.", wrongPw.getMessage());
        assertEquals(wrongPw.getMessage(), noUser.getMessage());
    }

    @Test
    void unverifiedAccountsCannotLogIn() {
        service.createStudent("asha@thapar.edu", "102203001", "secret123".toCharArray(), false);
        assertThrows(ValidationException.class, () -> service.login("asha@thapar.edu", "secret123".toCharArray()));
    }

    @Test
    void passwordHashesAreSaltedAndVerifiable() {
        String h1 = PasswordHasher.hash("secret123".toCharArray());
        String h2 = PasswordHasher.hash("secret123".toCharArray());
        assertNotEquals(h1, h2, "each hash gets its own salt");
        assertTrue(h1.startsWith("pbkdf2$" + PasswordHasher.ITERATIONS + "$"));
        assertTrue(PasswordHasher.verify("secret123".toCharArray(), h1));
        assertFalse(PasswordHasher.verify("secret124".toCharArray(), h1));
        assertFalse(PasswordHasher.verify("secret123".toCharArray(), "garbage"));
        assertFalse(PasswordHasher.verify("secret123".toCharArray(), null));
    }
}
