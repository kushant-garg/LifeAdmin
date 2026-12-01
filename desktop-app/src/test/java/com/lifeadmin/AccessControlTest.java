package com.lifeadmin;

import com.lifeadmin.dao.ChoreDao;
import com.lifeadmin.dao.Database;
import com.lifeadmin.dao.DocumentDao;
import com.lifeadmin.model.Chore;
import com.lifeadmin.model.Document;
import com.lifeadmin.model.DocumentType;
import com.lifeadmin.model.User;
import com.lifeadmin.service.AccessDeniedException;
import com.lifeadmin.service.ChoreFilter;
import com.lifeadmin.service.ChoreService;
import com.lifeadmin.service.DocumentService;
import com.lifeadmin.service.Session;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Students only see their own data; authorities and logged-out users see no chores at all. */
class AccessControlTest {

    @TempDir
    Path temp;

    private Database db;
    private Session session;
    private ChoreService chores;
    private DocumentService documents;
    private User asha;
    private User ravi;
    private User guard;

    @BeforeEach
    void setUp() throws Exception {
        db = Database.inMemory();
        session = new Session();
        chores = new ChoreService(new ChoreDao(db), session, Clock.systemDefaultZone());
        documents = new DocumentService(new DocumentDao(db), chores, session, (img, r) -> "", temp.resolve("store"));
        asha = TestUsers.student(db, "asha@thapar.edu", "102203001");
        ravi = TestUsers.student(db, "ravi@thapar.edu", "102203002");
        guard = TestUsers.authority(db, "guard@thapar.edu");
    }

    @AfterEach
    void tearDown() throws Exception {
        db.close();
    }

    @Test
    void studentsOnlySeeTheirOwnChores() {
        session.login(asha);
        chores.add(new Chore("Asha's fee", LocalDate.now().plusDays(3)));
        session.login(ravi);
        chores.add(new Chore("Ravi's fee", LocalDate.now().plusDays(3)));

        assertEquals(1, chores.list(ChoreFilter.ALL, null).size());
        assertEquals("Ravi's fee", chores.list(ChoreFilter.ALL, null).get(0).getTitle());
        assertTrue(chores.list(ChoreFilter.ALL, "Asha").isEmpty(), "search must not reach other students");
    }

    @Test
    void studentCannotEditOrDeleteAnotherStudentsChore() {
        session.login(asha);
        Chore ashas = chores.add(new Chore("Asha's fee", LocalDate.now()));

        session.login(ravi);
        ashas.setTitle("Hacked");
        assertThrows(AccessDeniedException.class, () -> chores.update(ashas));
        assertThrows(AccessDeniedException.class, () -> chores.delete(ashas));
        assertThrows(AccessDeniedException.class, () -> chores.requireOwned(ashas.getId()));

        session.login(asha);
        assertEquals("Asha's fee", chores.list(ChoreFilter.ALL, null).get(0).getTitle());
    }

    @Test
    void studentCannotSeeOrRemoveAnotherStudentsDocuments() throws Exception {
        session.login(asha);
        Chore ashas = chores.add(new Chore("Asha's fee", LocalDate.now()));
        Document doc = documents.attach(ashas, Files.writeString(temp.resolve("fee.pdf"), "x"),
                DocumentType.OTHER, null, null);

        session.login(ravi);
        assertTrue(documents.documentsFor(ashas).isEmpty());
        assertTrue(documents.documentCounts().isEmpty());
        assertThrows(AccessDeniedException.class, () -> documents.remove(doc));
        assertThrows(AccessDeniedException.class, () -> documents.attach(ashas,
                Files.writeString(temp.resolve("evil.pdf"), "x"), DocumentType.OTHER, null, null));
        assertTrue(Files.exists(doc.getStoredPath()), "Asha's file must still be there");
    }

    @Test
    void authorityCannotTouchChores() {
        session.login(asha);
        chores.add(new Chore("Asha's fee", LocalDate.now()));

        session.login(guard);
        assertThrows(AccessDeniedException.class, () -> chores.list(ChoreFilter.ALL, null));
        assertThrows(AccessDeniedException.class, () -> chores.add(new Chore("x", LocalDate.now())));
        assertThrows(AccessDeniedException.class, () -> documents.documentCounts());
    }

    @Test
    void nothingWorksWhenLoggedOut() {
        session.logout();
        AccessDeniedException e = assertThrows(AccessDeniedException.class, () -> chores.list(ChoreFilter.ALL, null));
        assertEquals("Please log in first.", e.getMessage());
    }

    @Test
    void storedFilesGoIntoEachStudentsOwnFolder() throws Exception {
        session.login(asha);
        Chore c = chores.add(new Chore("Fee", LocalDate.now()));
        Document d = documents.attach(c, Files.writeString(temp.resolve("a.pdf"), "x"), DocumentType.OTHER, null, null);
        assertEquals(temp.resolve("store").resolve(String.valueOf(asha.getId())), d.getStoredPath().getParent());
    }
}
