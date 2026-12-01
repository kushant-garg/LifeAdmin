package com.lifeadmin;

import com.lifeadmin.dao.Database;
import com.lifeadmin.dao.ProfileDao;
import com.lifeadmin.dao.QrDao;
import com.lifeadmin.dao.ScanLogDao;
import com.lifeadmin.dao.UserDao;
import com.lifeadmin.model.User;
import com.lifeadmin.service.AccessDeniedException;
import com.lifeadmin.service.ProfileService;
import com.lifeadmin.service.QrService;
import com.lifeadmin.service.ScanLogService;
import com.lifeadmin.service.ScanService;
import com.lifeadmin.service.Session;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ScanLogServiceTest {

    @TempDir
    Path temp;

    private Database db;
    private Session session;
    private MutableClock clock;
    private ProfileService profiles;
    private QrService qr;
    private ScanService scans;
    private ScanLogService log;
    private User asha;
    private User guard;
    private User warden;

    @BeforeEach
    void setUp() throws Exception {
        db = Database.inMemory();
        session = new Session();
        clock = new MutableClock(Instant.parse("2026-12-01T10:00:00Z"), ZoneId.of("Asia/Kolkata"));
        profiles = new ProfileService(new ProfileDao(db), session, (img, r) -> "", temp.resolve("uploads"), clock);
        qr = new QrService(new QrDao(db), profiles, session, clock, Duration.ofMinutes(2));
        scans = new ScanService(qr, new UserDao(db), new ProfileDao(db), session, clock);
        log = new ScanLogService(new ScanLogDao(db), session);
        scans.setListener(log);
        asha = TestUsers.student(db, "asha@thapar.edu", "102203001");
        guard = TestUsers.authority(db, "guard@thapar.edu");
        warden = TestUsers.authority(db, "warden@thapar.edu");
    }

    @AfterEach
    void tearDown() throws Exception {
        db.close();
    }

    private String ashaQr() throws Exception {
        session.login(asha);
        profiles.saveDetails("Asha Sharma", null, null, null);
        Path card = temp.resolve("card.png");
        ImageIO.write(new BufferedImage(30, 20, BufferedImage.TYPE_INT_RGB), "png", card.toFile());
        profiles.uploadIdCard(card);
        return qr.generateMyQr().payload();
    }

    @Test
    void everyScanIsLoggedWithResultStudentAndScanner() throws Exception {
        String payload = ashaQr();
        session.login(guard);
        scans.verify(payload);
        clock.advance(Duration.ofSeconds(5));
        scans.verify("not a pass");

        List<com.lifeadmin.dao.ScanLogDao.Entry> h = log.history(false);
        assertEquals(2, h.size());
        assertEquals("NOT_LIFEADMIN", h.get(0).result(), "newest first");
        assertNull(h.get(0).studentId(), "no student for a bad code");
        assertEquals("VALID", h.get(1).result());
        assertEquals("Asha Sharma", h.get(1).studentName());
        assertEquals("102203001", h.get(1).studentRoll());
        assertEquals(guard.getId(), h.get(1).scannerId());
    }

    @Test
    void canFilterToOwnScans() throws Exception {
        String payload = ashaQr();
        session.login(guard);
        scans.verify(payload);
        session.login(warden);
        scans.verify(payload);
        scans.verify("junk");

        assertEquals(3, log.history(false).size(), "authorities see everyone's scans");
        assertEquals(2, log.history(true).size());
        session.login(guard);
        assertEquals(1, log.history(true).size());
    }

    @Test
    void studentsCannotSeeTheHistory() {
        session.login(asha);
        assertThrows(AccessDeniedException.class, () -> log.history(false));
        session.logout();
        assertThrows(AccessDeniedException.class, () -> log.history(false));
    }
}
