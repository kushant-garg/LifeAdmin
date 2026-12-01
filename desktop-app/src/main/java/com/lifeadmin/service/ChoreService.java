package com.lifeadmin.service;

import com.lifeadmin.dao.ChoreDao;
import com.lifeadmin.model.Chore;
import com.lifeadmin.model.ChoreStatus;
import com.lifeadmin.model.Recurrence;
import com.lifeadmin.model.Role;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Rules for creating, editing and completing chores. The UI talks to this
 * class rather than to the DAO so validation is applied in one place.
 *
 * <p>Every method checks that a STUDENT is logged in and only works on that
 * student's own chores. Authorities cannot see chores at all.
 */
public class ChoreService {

    public static final int MAX_TITLE_LENGTH = 100;

    private final ChoreDao dao;
    private final Session session;
    private final Clock clock;

    public ChoreService(ChoreDao dao, Session session, Clock clock) {
        this.dao = dao;
        this.session = session;
        this.clock = clock;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    /** The logged-in student's id; throws if no student is logged in. */
    private long me() {
        return session.require(Role.STUDENT).getId();
    }

    public Chore add(Chore chore) {
        long owner = me();
        validate(chore);
        chore.setTitle(chore.getTitle().trim());
        chore.setCreatedAt(LocalDateTime.now(clock));
        syncCompletedAt(chore);
        return dao.insert(chore, owner);
    }

    public void update(Chore chore) {
        long owner = me();
        if (chore.getId() <= 0) {
            throw new IllegalArgumentException("Chore has not been saved yet");
        }
        validate(chore);
        chore.setTitle(chore.getTitle().trim());
        syncCompletedAt(chore);
        if (!dao.update(chore, owner)) {
            throw new AccessDeniedException("This chore doesn't exist or isn't yours.");
        }
    }

    public void delete(Chore chore) {
        if (!dao.delete(chore.getId(), me())) {
            throw new AccessDeniedException("This chore doesn't exist or isn't yours.");
        }
    }

    /** Loads one of the logged-in student's chores, or throws if it isn't theirs. */
    public Chore requireOwned(long choreId) {
        return dao.findById(choreId, me())
                .orElseThrow(() -> new AccessDeniedException("This chore doesn't exist or isn't yours."));
    }

    /**
     * Moves a chore to a new status. Completing a recurring chore schedules
     * the next occurrence, which is returned so the UI can mention it.
     */
    public Optional<Chore> changeStatus(Chore chore, ChoreStatus newStatus) {
        boolean completingNow = newStatus == ChoreStatus.COMPLETED && !chore.isCompleted();
        chore.setStatus(newStatus);
        update(chore);

        if (completingNow && chore.getRecurrence() != Recurrence.NONE) {
            LocalDate nextDue = chore.getRecurrence().next(chore.getDueDate());
            // If the chore was finished very late, skip occurrences that are already in the past.
            while (nextDue.isBefore(today())) {
                nextDue = chore.getRecurrence().next(nextDue);
            }
            return Optional.of(add(chore.copyForNextOccurrence(nextDue)));
        }
        return Optional.empty();
    }

    public List<Chore> list(ChoreFilter filter, String searchText) {
        long owner = me();
        LocalDate today = today();
        List<Chore> source = (searchText == null || searchText.isBlank())
                ? dao.findAll(owner) : dao.search(owner, searchText);
        return source.stream().filter(c -> filter.matches(c, today)).toList();
    }

    /** Unfinished chores that are overdue or due within {@code days} days: used for reminders. */
    public List<Chore> needingAttention(int days) {
        LocalDate today = today();
        return dao.findAll(me()).stream()
                .filter(c -> !c.isCompleted() && c.daysUntilDue(today) <= days)
                .toList();
    }

    public List<String> categories() {
        return dao.categories(me());
    }

    private void validate(Chore c) {
        if (c.getTitle() == null || c.getTitle().isBlank()) {
            throw new ValidationException("Please give the chore a title.");
        }
        if (c.getTitle().trim().length() > MAX_TITLE_LENGTH) {
            throw new ValidationException("The title must be at most " + MAX_TITLE_LENGTH + " characters.");
        }
        if (c.getDueDate() == null) {
            throw new ValidationException("Please choose a due date.");
        }
        if (c.getDueDate().getYear() < 1900 || c.getDueDate().getYear() > 2200) {
            throw new ValidationException("The due date looks wrong: " + c.getDueDate());
        }
    }

    private void syncCompletedAt(Chore c) {
        if (c.isCompleted() && c.getCompletedAt() == null) {
            c.setCompletedAt(LocalDateTime.now(clock));
        } else if (!c.isCompleted()) {
            c.setCompletedAt(null);
        }
    }
}
