package com.lifeadmin;

import java.time.LocalDate;

public class ChoreReminder {
    private final int choreId;
    private final String title;
    private final LocalDate dueDate;
    private final int daysBefore;

    public ChoreReminder(int choreId, String title, LocalDate dueDate, int daysBefore) {
        this.choreId = choreId;
        this.title = title;
        this.dueDate = dueDate;
        this.daysBefore = daysBefore;
    }

    public int getChoreId() { return choreId; }
    public String getTitle() { return title; }
    public LocalDate getDueDate() { return dueDate; }
    public int getDaysBefore() { return daysBefore; }
}
