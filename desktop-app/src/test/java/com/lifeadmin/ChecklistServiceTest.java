package com.lifeadmin;

import com.lifeadmin.dao.ChoreDao;
import com.lifeadmin.dao.Database;
import com.lifeadmin.dao.SubtaskDao;
import com.lifeadmin.model.Chore;
import com.lifeadmin.service.AccessDeniedException;
import com.lifeadmin.service.ChecklistService;
import com.lifeadmin.service.ChoreService;
import com.lifeadmin.service.Session;
import com.lifeadmin.service.ValidationException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChecklistServiceTest {

    @Test
    void stepsBelongToTheChoreOwnerOnly() throws Exception {
        try (Database db = Database.inMemory()) {
            Session session = new Session();
            ChoreService chores = new ChoreService(new ChoreDao(db), session, Clock.systemDefaultZone());
            ChecklistService list = new ChecklistService(new SubtaskDao(db), chores, session);
            session.login(TestUsers.student(db, "asha@thapar.edu", "102203001"));
            Chore c = chores.add(new Chore("Renew passport", LocalDate.now()));

            list.add(c.getId(), "Fill form");
            list.add(c.getId(), "Book appointment");
            assertThrows(ValidationException.class, () -> list.add(c.getId(), "  "));
            long first = list.items(c.getId()).get(0).id();
            list.setDone(first, true);
            assertTrue(list.items(c.getId()).get(0).done());

            session.login(TestUsers.student(db, "ravi@thapar.edu", "102203002"));
            assertTrue(list.items(c.getId()).isEmpty(), "other students see nothing");
            assertThrows(AccessDeniedException.class, () -> list.add(c.getId(), "x"));
            assertThrows(AccessDeniedException.class, () -> list.setDone(first, false));
            assertThrows(AccessDeniedException.class, () -> list.delete(first));

            session.login(TestUsers.authority(db, "guard@thapar.edu"));
            assertThrows(AccessDeniedException.class, () -> list.items(c.getId()));
        }
    }

    @Test
    void deletingTheChoreRemovesItsSteps() throws Exception {
        try (Database db = Database.inMemory()) {
            Session session = new Session();
            ChoreService chores = new ChoreService(new ChoreDao(db), session, Clock.systemDefaultZone());
            ChecklistService list = new ChecklistService(new SubtaskDao(db), chores, session);
            session.login(TestUsers.student(db, "asha@thapar.edu", "102203001"));
            Chore c = chores.add(new Chore("Pay fee", LocalDate.now()));
            list.add(c.getId(), "Get receipt");
            chores.delete(c);
            assertEquals(0, list.items(c.getId()).size());
        }
    }
}
