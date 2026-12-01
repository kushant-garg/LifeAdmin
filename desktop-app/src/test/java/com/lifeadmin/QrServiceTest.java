package com.lifeadmin;

import com.lifeadmin.dao.Database;
import com.lifeadmin.dao.ProfileDao;
import com.lifeadmin.dao.QrDao;
import com.lifeadmin.model.User;
import com.lifeadmin.service.AccessDeniedException;
import com.lifeadmin.service.ProfileService;
import com.lifeadmin.service.QrService;
import com.lifeadmin.service.QrService.IssuedQr;
import com.lifeadmin.service.Session;
import com.lifeadmin.service.ValidationException;
import com.lifeadmin.util.QrCodes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QrServiceTest {

    @TempDir
    Path temp;

    private Database db;
    private Session session;
    private MutableClock clock;
    private ProfileService profiles;
    private QrDao qrDao;
    private QrService qr;
    private User asha;

    @BeforeEach
    void setUp() throws Exception {
        db = Database.inMemory();
        session = new Session();
        clock = new MutableClock(Instant.parse("2026-12-01T10:00:00Z"), ZoneId.of("Asia/Kolkata"));
        profiles = new ProfileService(new ProfileDao(db), session, (img, r) -> "", temp.resolve("uploads"), clock);
        qrDao = new QrDao(db);
        profiles.setOnIdCardRemoved(qrDao::revokeAll);
        qr = new QrService(qrDao, profiles, session, clock, Duration.ofMinutes(2));
        asha = TestUsers.student(db, "asha@thapar.edu", "102203001");
        session.login(asha);
    }

    @AfterEach
    void tearDown() throws Exception {
        db.close();
    }

    private void uploadIdCard() throws Exception {
        Path card = temp.resolve("card.png");
        ImageIO.write(new BufferedImage(30, 20, BufferedImage.TYPE_INT_RGB), "png", card.toFile());
        profiles.uploadIdCard(card);
    }

    private String token(IssuedQr q) {
        return QrService.extractToken(q.payload()).orElseThrow();
    }

    @Test
    void needsAnIdCardFirst() {
        ValidationException e = assertThrows(ValidationException.class, qr::generateMyQr);
        assertTrue(e.getMessage().contains("ID card"));
    }

    @Test
    void qrHoldsOnlyARandomTokenAndOnlyItsHashIsStored() throws Exception {
        uploadIdCard();
        IssuedQr q = qr.generateMyQr();
        assertTrue(q.payload().startsWith("LIFEADMIN:"));
        assertFalse(q.payload().contains("102203001"), "no roll number in the QR");
        assertFalse(q.payload().toLowerCase().contains("asha"), "no name or email in the QR");
        assertEquals(clock.instant().atZone(clock.getZone()).toLocalDateTime().plusMinutes(2), q.expiresAt());

        try (Statement st = db.connection().createStatement();
             ResultSet rs = st.executeQuery("SELECT token_hash FROM qr_tokens")) {
            assertTrue(rs.next());
            assertNotEquals(token(q), rs.getString(1), "the token itself is never stored");
            assertEquals(64, rs.getString(1).length());
        }
        assertEquals(asha.getId(), qr.lookup(token(q)).orElseThrow().userId());
    }

    @Test
    void eachQrIsDifferentAndANewOneCancelsTheOld() throws Exception {
        uploadIdCard();
        IssuedQr first = qr.generateMyQr();
        IssuedQr second = qr.generateMyQr();
        assertNotEquals(first.payload(), second.payload());
        assertTrue(qr.lookup(token(first)).orElseThrow().revoked(), "old QR is cancelled");
        assertFalse(qr.lookup(token(second)).orElseThrow().revoked());
    }

    @Test
    void removingTheIdCardCancelsTheQr() throws Exception {
        uploadIdCard();
        IssuedQr q = qr.generateMyQr();
        profiles.removeIdCard();
        assertTrue(qr.lookup(token(q)).orElseThrow().revoked());
        assertThrows(ValidationException.class, qr::generateMyQr);
    }

    @Test
    void onlyStudentsCanMakeAQr() throws Exception {
        uploadIdCard();
        session.login(TestUsers.authority(db, "guard@thapar.edu"));
        assertThrows(AccessDeniedException.class, qr::generateMyQr);
        session.logout();
        assertThrows(AccessDeniedException.class, qr::generateMyQr);
    }

    @Test
    void readsTokensFromScansAndRejectsJunk() {
        String t = "A".repeat(43);
        assertEquals(t, QrService.extractToken("LIFEADMIN:" + t).orElseThrow());
        assertEquals(t, QrService.extractToken("  lifeadmin:" + t + "\n").orElseThrow(), "barcode scanners add spaces/newlines");
        assertEquals(t, QrService.extractToken(t).orElseThrow(), "the bare token can be typed in");
        assertTrue(QrService.extractToken("https://example.com").isEmpty());
        assertTrue(QrService.extractToken("LIFEADMIN:short").isEmpty());
        assertTrue(QrService.extractToken("LIFEADMIN:" + "A".repeat(42) + "'").isEmpty(), "odd characters rejected");
        assertTrue(QrService.extractToken(null).isEmpty());
    }

    @Test
    void theQrImageCanBeReadBack() throws Exception {
        uploadIdCard();
        IssuedQr q = qr.generateMyQr();
        BufferedImage img = QrCodes.toBufferedImage(QrCodes.encode(q.payload(), 300));
        assertEquals(q.payload(), QrCodes.decode(img).orElseThrow());
        assertTrue(QrCodes.decode(new BufferedImage(50, 50, BufferedImage.TYPE_INT_RGB)).isEmpty());
    }
}
