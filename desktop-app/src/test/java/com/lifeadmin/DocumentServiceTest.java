package com.lifeadmin;

import com.lifeadmin.dao.ChoreDao;
import com.lifeadmin.dao.Database;
import com.lifeadmin.dao.DocumentDao;
import com.lifeadmin.model.Chore;
import com.lifeadmin.model.Document;
import com.lifeadmin.model.DocumentType;
import com.lifeadmin.model.Recurrence;
import com.lifeadmin.service.ChoreFilter;
import com.lifeadmin.service.ChoreService;
import com.lifeadmin.service.DocumentService;
import com.lifeadmin.service.Session;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Uses a fake OCR engine, so these tests do not need Tesseract. */
class DocumentServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 30);

    @TempDir
    Path temp;

    private Database db;
    private ChoreService chores;
    private DocumentService documents;

    @BeforeEach
    void setUp() throws Exception {
        db = Database.inMemory();
        Clock fixed = Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        Session session = new Session();
        session.login(TestUsers.student(db, "asha@thapar.edu", "102203001"));
        chores = new ChoreService(new ChoreDao(db), session, fixed);
        String fakeOcrText = "CERTIFICATE OF BIRTH\nName: Test Child\nDate of Birth: 14/02/2010\nDate of Issue: 01/03/2010";
        documents = new DocumentService(new DocumentDao(db), chores, session, (image, region) -> fakeOcrText,
                temp.resolve("store"));
    }

    @AfterEach
    void tearDown() throws Exception {
        db.close();
    }

    @Test
    void scanFindsDateOfBirth() throws Exception {
        var result = documents.scan(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), null,
                DocumentType.BIRTH_CERTIFICATE);
        assertEquals(LocalDate.of(2010, 2, 14), result.candidates().get(0).date());
    }

    @Test
    void birthCertificateBecomesYearlyBirthdayChoreWithDocumentStored() throws Exception {
        Path scan = Files.writeString(temp.resolve("birth.png"), "pretend image");

        Chore chore = documents.createChoreFromDocument(scan, DocumentType.BIRTH_CERTIFICATE, "Birthday: Test Child",
                LocalDate.of(2010, 2, 14), Recurrence.YEARLY, "ocr text");

        assertEquals(LocalDate.of(2027, 2, 14), chore.getDueDate()); // next birthday after 30 Nov 2026
        assertEquals(Recurrence.YEARLY, chore.getRecurrence());
        List<Document> docs = documents.documentsFor(chore);
        assertEquals(1, docs.size());
        assertTrue(Files.exists(docs.get(0).getStoredPath()));
        assertEquals(LocalDate.of(2010, 2, 14), docs.get(0).getExtractedDate());
        assertEquals(1, documents.documentCounts().get(chore.getId()));
    }

    @Test
    void deletingChoreRemovesItsFiles() throws Exception {
        Path file = Files.writeString(temp.resolve("bill.pdf"), "pdf");
        Chore chore = chores.add(new Chore("Pay bill", TODAY));
        Document doc = documents.attach(chore, file, DocumentType.OTHER, null, null);

        documents.deleteChoreWithDocuments(chore);

        assertFalse(Files.exists(doc.getStoredPath()));
        assertTrue(chores.list(ChoreFilter.ALL, null).isEmpty());
        assertTrue(Files.exists(file), "the user's original file must not be touched");
    }
}
