package com.lifeadmin;

import com.lifeadmin.dao.ChoreDao;
import com.lifeadmin.dao.Database;
import com.lifeadmin.model.Chore;
import com.lifeadmin.model.ChoreStatus;
import com.lifeadmin.model.Recurrence;
import com.lifeadmin.service.ChoreFilter;
import com.lifeadmin.service.ChoreService;
import com.lifeadmin.service.Session;
import com.lifeadmin.service.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChoreServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 30);

    private Database db;
    private ChoreService service;

    @BeforeEach
    void setUp() throws Exception {
        db = Database.inMemory();
        Clock fixed = Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        Session session = new Session();
        session.login(TestUsers.student(db, "asha@thapar.edu", "102203001"));
        service = new ChoreService(new ChoreDao(db), session, fixed);
    }

    @AfterEach
    void tearDown() throws Exception {
        db.close();
    }

    @Test
    void addsAndReadsBackAChore() {
        Chore c = new Chore("  Pay electricity bill ", TODAY.plusDays(5));
        c.setCategory("Bills");
        service.add(c);

        List<Chore> all = service.list(ChoreFilter.ALL, null);
        assertEquals(1, all.size());
        assertEquals("Pay electricity bill", all.get(0).getTitle());
        assertEquals("Bills", all.get(0).getCategory());
        assertEquals(ChoreStatus.PENDING, all.get(0).getStatus());
    }

    @Test
    void rejectsMissingTitleOrDate() {
        assertThrows(ValidationException.class, () -> service.add(new Chore(" ", TODAY)));
        assertThrows(ValidationException.class, () -> service.add(new Chore("No date", null)));
        assertThrows(ValidationException.class, () -> service.add(new Chore("x".repeat(101), TODAY)));
    }

    @Test
    void completingARecurringChoreSchedulesTheNextOne() {
        Chore rent = new Chore("Pay rent", TODAY.plusDays(1));
        rent.setRecurrence(Recurrence.MONTHLY);
        service.add(rent);

        Optional<Chore> next = service.changeStatus(rent, ChoreStatus.COMPLETED);

        assertTrue(next.isPresent());
        assertEquals(TODAY.plusDays(1).plusMonths(1), next.get().getDueDate());
        assertEquals(ChoreStatus.PENDING, next.get().getStatus());
        assertNotNull(rent.getCompletedAt());
        assertEquals(2, service.list(ChoreFilter.ALL, null).size());
    }

    @Test
    void lateCompletionSkipsOccurrencesAlreadyInThePast() {
        Chore water = new Chore("Water plants", TODAY.minusDays(20));
        water.setRecurrence(Recurrence.WEEKLY);
        service.add(water);

        Chore next = service.changeStatus(water, ChoreStatus.COMPLETED).orElseThrow();
        assertFalse(next.getDueDate().isBefore(TODAY));
    }

    @Test
    void oneTimeChoreHasNoNextOccurrence() {
        Chore c = service.add(new Chore("Renew passport", TODAY));
        assertTrue(service.changeStatus(c, ChoreStatus.COMPLETED).isEmpty());
        service.changeStatus(c, ChoreStatus.PENDING);
        assertEquals(null, c.getCompletedAt());
    }

    @Test
    void filtersAndSearch() {
        service.add(new Chore("Overdue tax", TODAY.minusDays(2)));
        service.add(new Chore("Soon insurance", TODAY.plusDays(3)));
        service.add(new Chore("Later licence", TODAY.plusDays(40)));
        Chore done = service.add(new Chore("Done thing", TODAY));
        service.changeStatus(done, ChoreStatus.COMPLETED);

        assertEquals(1, service.list(ChoreFilter.OVERDUE, null).size());
        assertEquals(1, service.list(ChoreFilter.UPCOMING, null).size());
        assertEquals(3, service.list(ChoreFilter.ACTIVE, null).size());
        assertEquals(1, service.list(ChoreFilter.COMPLETED, null).size());
        assertEquals(1, service.list(ChoreFilter.ALL, "insur").size());
        assertEquals(2, service.needingAttention(3).size());
    }

    @Test
    void deleteRemovesChore() {
        Chore c = service.add(new Chore("Temp", TODAY));
        service.delete(c);
        assertTrue(service.list(ChoreFilter.ALL, null).isEmpty());
    }
}
