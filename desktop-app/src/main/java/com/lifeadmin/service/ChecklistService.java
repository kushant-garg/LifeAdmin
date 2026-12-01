package com.lifeadmin.service;

import com.lifeadmin.dao.SubtaskDao;
import com.lifeadmin.dao.SubtaskDao.Subtask;
import com.lifeadmin.model.Role;

import java.util.List;

/** Sub-task checklists on a student's own chores. */
public class ChecklistService {

    public static final int MAX_TITLE = 100;

    private final SubtaskDao dao;
    private final ChoreService chores;
    private final Session session;

    public ChecklistService(SubtaskDao dao, ChoreService chores, Session session) {
        this.dao = dao;
        this.chores = chores;
        this.session = session;
    }

    private long me() {
        return session.require(Role.STUDENT).getId();
    }

    public List<Subtask> items(long choreId) {
        return dao.list(choreId, me());
    }

    public void add(long choreId, String title) {
        String t = title == null ? "" : title.trim();
        if (t.isEmpty() || t.length() > MAX_TITLE) {
            throw new ValidationException("Enter a step of 1 to " + MAX_TITLE + " characters.");
        }
        chores.requireOwned(choreId); // only on your own chores
        dao.add(choreId, t);
    }

    public void setDone(long itemId, boolean done) {
        if (!dao.setDone(itemId, done, me())) {
            throw new AccessDeniedException("This checklist item isn't yours.");
        }
    }

    public void delete(long itemId) {
        if (!dao.delete(itemId, me())) {
            throw new AccessDeniedException("This checklist item isn't yours.");
        }
    }
}
