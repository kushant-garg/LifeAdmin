package com.lifeadmin.service;

import com.lifeadmin.model.Chore;

import java.time.LocalDate;

/** The views offered on the dashboard. */
public enum ChoreFilter {
    ACTIVE("Active"),
    UPCOMING("Next 7 days"),
    OVERDUE("Overdue"),
    COMPLETED("Completed"),
    ALL("All");

    public static final int UPCOMING_DAYS = 7;

    private final String label;

    ChoreFilter(String label) {
        this.label = label;
    }

    public boolean matches(Chore c, LocalDate today) {
        return switch (this) {
            case ALL -> true;
            case ACTIVE -> !c.isCompleted();
            case COMPLETED -> c.isCompleted();
            case OVERDUE -> c.isOverdue(today);
            case UPCOMING -> !c.isCompleted()
                    && !c.getDueDate().isBefore(today)
                    && c.daysUntilDue(today) <= UPCOMING_DAYS;
        };
    }

    public String label() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
