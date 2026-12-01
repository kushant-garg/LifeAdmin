package com.lifeadmin.model;

import java.time.LocalDate;

/** How often a chore repeats. Completing a recurring chore schedules the next one. */
public enum Recurrence {
    NONE("One-time"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    QUARTERLY("Every 3 months"),
    YEARLY("Yearly");

    private final String label;

    Recurrence(String label) {
        this.label = label;
    }

    /** The due date of the next occurrence, or {@code null} for one-time chores. */
    public LocalDate next(LocalDate from) {
        return switch (this) {
            case NONE -> null;
            case DAILY -> from.plusDays(1);
            case WEEKLY -> from.plusWeeks(1);
            case MONTHLY -> from.plusMonths(1);
            case QUARTERLY -> from.plusMonths(3);
            case YEARLY -> from.plusYears(1);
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
