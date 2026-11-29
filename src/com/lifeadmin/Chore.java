package com.lifeadmin;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Chore {
    private int id;
    private String title;
    private LocalDate dueDate;
    private String category;
    private boolean isDone;
    private int userId;
    private String recurrence;
    private List<Integer> reminderDaysBefore;
    private LocalDate recurrenceAnchorDate;

    public Chore(int id, String title, LocalDate dueDate, String category, boolean isDone, int userId, String recurrence) {
        this(id, title, dueDate, category, isDone, userId, recurrence,
                ReminderSchedule.DEFAULT_DAYS_BEFORE, dueDate);
    }

    public Chore(int id, String title, LocalDate dueDate, String category, boolean isDone,
                 int userId, String recurrence, List<Integer> reminderDaysBefore,
                 LocalDate recurrenceAnchorDate) {
        this.id = id;
        this.title = title;
        this.dueDate = dueDate;
        this.category = category;
        this.isDone = isDone;
        this.userId = userId;
        this.recurrence = recurrence;
        this.reminderDaysBefore = Collections.unmodifiableList(new ArrayList<>(reminderDaysBefore));
        this.recurrenceAnchorDate = recurrenceAnchorDate == null ? dueDate : recurrenceAnchorDate;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public LocalDate getDueDate() { return dueDate; }
    public String getCategory() { return category; }
    public boolean isDone() { return isDone; }
    public int getUserId() { return userId; }
    public String getRecurrence() { return recurrence; }
    public List<Integer> getReminderDaysBefore() { return reminderDaysBefore; }
    public LocalDate getRecurrenceAnchorDate() { return recurrenceAnchorDate; }
    public void setDone(boolean done) { isDone = done; }

    @Override
    public String toString() {
        return title + " | due " + dueDate + " | " + category + " | done=" + isDone;
    }
}