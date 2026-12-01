package com.lifeadmin;

import com.lifeadmin.dao.Database;
import com.lifeadmin.dao.ProfileDao;
import com.lifeadmin.model.RollCheck;
import com.lifeadmin.model.StudentProfile;
import com.lifeadmin.model.StudentProfile.MessStatus;
import com.lifeadmin.model.User;
import com.lifeadmin.ocr.OcrException;
import com.lifeadmin.service.AccessDeniedException;
import com.lifeadmin.service.ProfileService;
import com.lifeadmin.service.Session;
import com.lifeadmin.service.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    @TempDir
    Path temp;

    private Database db;
    private Session session;
    private ProfileService profiles;
    private User asha;
    private User ravi;
    private final AtomicReference<String> ocrText = new AtomicReference<>("");

    @BeforeEach
    void setUp() throws Exception {
        db = Database.inMemory();
        session = new Session();
        Clock clock = Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        profiles = new ProfileService(new ProfileDao(db), session, (img, region) -> {
            String t = ocrText.get();
            if (t == null) {
                throw new OcrException("OCR not available");
            }
            return t;
        }, temp.resolve("uploads"), clock);
        asha = TestUsers.student(db, "asha@thapar.edu", "102203001");
        ravi = TestUsers.student(db, "ravi@thapar.edu", "102203002");
        session.login(asha);
    }

    @AfterEach
    void tearDown() throws Exception {
        db.close();
    }

    private Path png(String name) throws Exception {
        Path p = temp.resolve(name);
        ImageIO.write(new BufferedImage(40, 25, BufferedImage.TYPE_INT_RGB), "png", p.toFile());
        return p;
    }

    private Path jpg(String name) throws Exception {
        Path p = temp.resolve(name);
        ImageIO.write(new BufferedImage(40, 25, BufferedImage.TYPE_INT_RGB), "jpg", p.toFile());
        return p;
    }

    @Test
    void newStudentHasAnEmptyProfile() {
        StudentProfile p = profiles.myProfile();
        assertEquals(asha.getId(), p.getUserId());
        assertFalse(p.hasIdCard());
        assertEquals(MessStatus.NOT_SET, p.messStatus(TODAY));
    }

    @Test
    void savesAndChecksDetails() {
        assertThrows(ValidationException.class, () -> profiles.saveDetails("  ", "Hostel J", null, null));
        assertThrows(ValidationException.class, () -> profiles.saveDetails("x".repeat(81), null, null, null));
        assertThrows(ValidationException.class, () -> profiles.saveDetails("Asha", null, TODAY, null));
        assertThrows(ValidationException.class, () -> profiles.saveDetails("Asha", null, TODAY, TODAY.minusDays(1)));

        profiles.saveDetails("  Asha   Sharma ", " Hostel J ", TODAY.minusMonths(4), TODAY.plusMonths(6));
        StudentProfile p = profiles.myProfile();
        assertEquals("Asha Sharma", p.getFullName());
        assertEquals("Hostel J", p.getHostel());
        assertEquals(MessStatus.ACTIVE, p.messStatus(TODAY));
    }

    @Test
    void messStatusFollowsTheDates() {
        StudentProfile p = new StudentProfile();
        p.setMessValidFrom(TODAY.plusDays(1));
        p.setMessValidTo(TODAY.plusDays(30));
        assertEquals(MessStatus.NOT_STARTED, p.messStatus(TODAY));
        p.setMessValidFrom(TODAY.minusDays(30));
        p.setMessValidTo(TODAY.minusDays(1));
        assertEquals(MessStatus.EXPIRED, p.messStatus(TODAY));
        p.setMessValidTo(TODAY);
        assertEquals(MessStatus.ACTIVE, p.messStatus(TODAY), "valid through the last day");
    }

    @Test
    void storesIdCardAsAPrivateCopyWithARandomName() throws Exception {
        Path original = png("my id card.png");
        StudentProfile p = profiles.uploadIdCard(original);

        assertTrue(p.hasIdCard());
        assertEquals("my id card.png", p.getIdCardName());
        assertEquals(temp.resolve("uploads").resolve(String.valueOf(asha.getId())), p.getIdCardPath().getParent());
        assertTrue(p.getIdCardPath().getFileName().toString().matches("idcard-[0-9a-f-]{36}\\.png"));
        assertEquals(Files.size(original), p.getIdCardSize());
        assertTrue(Files.exists(original), "the student's original file is not touched");
        assertNull(p.getIdCardRollCheck(), "OCR check runs separately");
    }

    @Test
    void acceptsJpgAndPdf() throws Exception {
        assertTrue(profiles.uploadIdCard(jpg("card.jpeg")).getIdCardPath().toString().endsWith(".jpg"));
        Path pdf = Files.writeString(temp.resolve("card.pdf"), "%PDF-1.4\n% scanned card\n");
        assertTrue(profiles.uploadIdCard(pdf).getIdCardPath().toString().endsWith(".pdf"));
    }

    @Test
    void rejectsWrongTypesFakesEmptyAndHugeFiles() throws Exception {
        ValidationException docx = assertThrows(ValidationException.class,
                () -> profiles.uploadIdCard(Files.writeString(temp.resolve("card.docx"), "x")));
        assertTrue(docx.getMessage().contains("JPG, PDF, PNG"), docx.getMessage());

        Path fakePng = temp.resolve("virus.png");
        Files.write(fakePng, new byte[]{'M', 'Z', 0, 0, 0, 0, 0, 0, 0, 0}); // a Windows program renamed to .png
        ValidationException fake = assertThrows(ValidationException.class, () -> profiles.uploadIdCard(fakePng));
        assertTrue(fake.getMessage().contains("isn't really a PNG"), fake.getMessage());

        assertThrows(ValidationException.class, () -> profiles.uploadIdCard(Files.createFile(temp.resolve("empty.png"))));

        Path huge = png("huge.png");
        try (RandomAccessFile f = new RandomAccessFile(huge.toFile(), "rw")) {
            f.setLength(6L * 1024 * 1024);
        }
        ValidationException big = assertThrows(ValidationException.class, () -> profiles.uploadIdCard(huge));
        assertTrue(big.getMessage().contains("limit is 5 MB"), big.getMessage());

        assertFalse(profiles.myProfile().hasIdCard());
        assertFalse(Files.exists(temp.resolve("uploads").resolve(String.valueOf(asha.getId()))) &&
                Files.list(temp.resolve("uploads").resolve(String.valueOf(asha.getId()))).findAny().isPresent(),
                "nothing is stored for rejected files");
    }

    @Test
    void replacingOrRemovingDeletesTheOldFile() throws Exception {
        Path first = profiles.uploadIdCard(png("a.png")).getIdCardPath();
        Path second = profiles.uploadIdCard(png("b.png")).getIdCardPath();
        assertFalse(Files.exists(first));
        assertTrue(Files.exists(second));

        StudentProfile removed = profiles.removeIdCard();
        assertFalse(removed.hasIdCard());
        assertFalse(Files.exists(second));
    }

    @Test
    void qrStaysLockedUntilTheIdCardIsUploaded() throws Exception {
        ValidationException e = assertThrows(ValidationException.class, profiles::requireReadyForQr);
        assertTrue(e.getMessage().contains("Upload your college ID card"));

        Path card = profiles.uploadIdCard(png("card.png")).getIdCardPath();
        profiles.requireReadyForQr();

        Files.delete(card); // file vanished from disk
        assertThrows(ValidationException.class, profiles::requireReadyForQr);

        profiles.uploadIdCard(png("card2.png"));
        profiles.removeIdCard();
        assertThrows(ValidationException.class, profiles::requireReadyForQr);
    }

    @Test
    void readsTheRollNumberOffTheCard() throws Exception {
        Path card = profiles.uploadIdCard(png("card.png")).getIdCardPath();

        ocrText.set("THAPAR INSTITUTE\nName: Asha Sharma\nRoll No: 1022 0300 1\nB.E. Computer Engg");
        assertEquals(RollCheck.MATCH, profiles.readRollNumber(card));

        ocrText.set("Name: Someone Else\nRoll No: 102299999");
        assertEquals(RollCheck.MISMATCH, profiles.readRollNumber(card));

        ocrText.set("a blurry photo with no numbers");
        assertEquals(RollCheck.NOT_FOUND, profiles.readRollNumber(card));

        ocrText.set(null); // OCR engine fails
        assertEquals(RollCheck.NOT_FOUND, profiles.readRollNumber(card));

        profiles.saveRollCheck(card, RollCheck.MATCH);
        assertEquals(RollCheck.MATCH, profiles.myProfile().getIdCardRollCheck());
    }

    @Test
    void rollComparisonForgivesCommonOcrMistakes() {
        assertEquals(RollCheck.MATCH, ProfileService.compareRoll("Roll: 1O22O3OO1", "102203001"));
        assertEquals(RollCheck.MATCH, ProfileService.compareRoll("ROLL NO.102203001", "102203001"));
        assertEquals(RollCheck.MATCH, ProfileService.compareRoll("roll 102-203-001", "102203001"));
        assertEquals(RollCheck.NOT_FOUND, ProfileService.compareRoll("Phone 98", "102203001"));
    }

    @Test
    void anOldOcrResultIsNotSavedOntoANewCard() throws Exception {
        Path oldCard = profiles.uploadIdCard(png("old.png")).getIdCardPath();
        profiles.uploadIdCard(png("new.png"));
        profiles.saveRollCheck(oldCard, RollCheck.MISMATCH);
        assertNull(profiles.myProfile().getIdCardRollCheck());
    }

    @Test
    void photosMustBeImages() throws Exception {
        assertTrue(Files.exists(profiles.uploadPhoto(png("me.png")).getPhotoPath()));
        Path pdf = Files.writeString(temp.resolve("me.pdf"), "%PDF-1.4\n");
        assertThrows(ValidationException.class, () -> profiles.uploadPhoto(pdf));
    }

    @Test
    void eachStudentOnlySeesTheirOwnProfile() throws Exception {
        profiles.saveDetails("Asha Sharma", "Hostel J", null, null);
        profiles.uploadIdCard(png("asha.png"));

        session.login(ravi);
        StudentProfile r = profiles.myProfile();
        assertEquals(ravi.getId(), r.getUserId());
        assertNull(r.getFullName());
        assertFalse(r.hasIdCard());
        assertThrows(ValidationException.class, profiles::requireReadyForQr, "Asha's card doesn't unlock Ravi's QR");
    }

    @Test
    void authoritiesAndLoggedOutUsersCannotUseProfiles() throws Exception {
        Path card = png("card.png");
        session.login(TestUsers.authority(db, "guard@thapar.edu"));
        assertThrows(AccessDeniedException.class, profiles::myProfile);
        assertThrows(AccessDeniedException.class, () -> profiles.uploadIdCard(card));
        assertThrows(AccessDeniedException.class, () -> profiles.saveDetails("x", null, null, null));
        session.logout();
        assertThrows(AccessDeniedException.class, profiles::myProfile);
    }
}
