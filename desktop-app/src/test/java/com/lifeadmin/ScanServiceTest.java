package com.lifeadmin;

import com.lifeadmin.dao.Database;
import com.lifeadmin.dao.ProfileDao;
import com.lifeadmin.dao.QrDao;
import com.lifeadmin.dao.UserDao;
import com.lifeadmin.model.RollCheck;
import com.lifeadmin.model.StudentProfile;
import com.lifeadmin.model.User;
import com.lifeadmin.service.AccessDeniedException;
import com.lifeadmin.service.ProfileService;
import com.lifeadmin.service.QrService;
import com.lifeadmin.service.ScanService;
import com.lifeadmin.service.ScanService.ScanResult;
import com.lifeadmin.service.ScanService.Status;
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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScanServiceTest {

    @TempDir
    Path temp;

    private Database db;
    private Session session;
    private MutableClock clock;
    private ProfileService profiles;
    private QrService qr;
    private ScanService scans;
    private User asha;
    private User guard;
    private final List<ScanResult> logged = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        db = Database.inMemory();
        session = new Session();
        clock = new MutableClock(Instant.parse("2026-12-01T10:00:00Z"), ZoneId.of("Asia/Kolkata"));
        profiles = new ProfileService(new ProfileDao(db), session, (img, r) -> "", temp.resolve("uploads"), clock);
        QrDao qrDao = new QrDao(db);
        profiles.setOnIdCardRemoved(qrDao::revokeAll);
        qr = new QrService(qrDao, profiles, session, clock, Duration.ofMinutes(2));
        scans = new ScanService(qr, new UserDao(db), new ProfileDao(db), session, clock);
        scans.setListener((who, result) -> logged.add(result));
        asha = TestUsers.student(db, "asha@thapar.edu", "102203001");
        guard = TestUsers.authority(db, "guard@thapar.edu");
    }

    @AfterEach
    void tearDown() throws Exception {
        db.close();
    }

    /** Asha fills in her profile, uploads an ID card and makes a QR. Returns the QR text. */
    private String ashaMakesQr() throws Exception {
        session.login(asha);
        LocalDate today = LocalDate.of(2026, 12, 1);
        profiles.saveDetails("Asha Sharma", "Hostel J", today.minusMonths(4), today.plusMonths(6));
        Path card = temp.resolve("card.png");
        ImageIO.write(new BufferedImage(30, 20, BufferedImage.TYPE_INT_RGB), "png", card.toFile());
        profiles.uploadIdCard(card);
        String payload = qr.generateMyQr().payload();
        session.login(guard);
        return payload;
    }

    @Test
    void validQrShowsTheStudentsIdentity() throws Exception {
        ScanResult r = scans.verify(ashaMakesQr());
        assertEquals(Status.VALID, r.status());
        assertEquals("Asha Sharma", r.student().fullName());
        assertEquals("102203001", r.student().rollNumber());
        assertEquals("Hostel J", r.student().hostel());
        assertEquals(StudentProfile.MessStatus.ACTIVE, r.student().messStatus());
        assertNotNull(r.student().idCard());
        assertEquals(1, logged.size(), "every scan is reported for the log");
    }

    @Test
    void expiredQrIsRejectedAndRevealsNothing() throws Exception {
        String payload = ashaMakesQr();
        clock.advance(Duration.ofMinutes(2).plusSeconds(1));
        ScanResult r = scans.verify(payload);
        assertEquals(Status.EXPIRED, r.status());
        assertNull(r.student(), "no name or photo for an expired code");
    }

    @Test
    void oldQrStopsWorkingWhenANewOneIsMade() throws Exception {
        String old = ashaMakesQr();
        session.login(asha);
        String fresh = qr.generateMyQr().payload();
        session.login(guard);
        assertEquals(Status.REPLACED, scans.verify(old).status());
        assertEquals(Status.VALID, scans.verify(fresh).status());
    }

    @Test
    void removingTheIdCardInvalidatesTheQr() throws Exception {
        String payload = ashaMakesQr();
        session.login(asha);
        profiles.removeIdCard();
        session.login(guard);
        assertEquals(Status.REPLACED, scans.verify(payload).status());
    }

    @Test
    void unknownAndForeignCodesAreRejected() {
        session.login(guard);
        assertEquals(Status.UNKNOWN, scans.verify("LIFEADMIN:" + "x".repeat(43)).status(), "well-formed but never issued");
        assertEquals(Status.NOT_LIFEADMIN, scans.verify("https://upi.example/pay?id=123").status());
        assertEquals(Status.NOT_LIFEADMIN, scans.verify("   ").status());
    }

    @Test
    void studentsCannotScanEvenWithAValidCode() throws Exception {
        String payload = ashaMakesQr();
        session.login(asha);
        assertThrows(AccessDeniedException.class, () -> scans.verify(payload));
        session.login(TestUsers.student(db, "ravi@thapar.edu", "102203002"));
        assertThrows(AccessDeniedException.class, () -> scans.verify(payload));
        session.logout();
        assertThrows(AccessDeniedException.class, () -> scans.verify(payload));
        assertTrue(logged.isEmpty(), "refused scans are not processed at all");
    }

    @Test
    void rollNumberMismatchIsFlaggedToTheGuard() throws Exception {
        String payload = ashaMakesQr();
        session.login(asha);
        StudentProfile p = profiles.myProfile();
        profiles.saveRollCheck(p.getIdCardPath(), RollCheck.MISMATCH);
        session.login(guard);
        ScanResult r = scans.verify(payload);
        assertEquals(Status.VALID, r.status());
        assertEquals(RollCheck.MISMATCH, r.student().rollCheck());
        assertTrue(r.message().contains("didn't match"));
    }

    @Test
    void expiredMessCardIsShown() throws Exception {
        String payload = ashaMakesQr();
        session.login(asha);
        profiles.saveDetails("Asha Sharma", "Hostel J", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 11, 30));
        session.login(guard);
        assertEquals(StudentProfile.MessStatus.EXPIRED, scans.verify(payload).student().messStatus());
    }
}
