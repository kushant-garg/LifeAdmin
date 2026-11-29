package com.lifeadmin;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

public final class RecurrenceSchedule {
    private RecurrenceSchedule() {
    }

    public static LocalDate nextDueDate(LocalDate anchorDate, LocalDate currentDueDate, String recurrence) {
        LocalDate anchor = anchorDate == null ? currentDueDate : anchorDate;
        if (currentDueDate.isBefore(anchor)) {
            throw new IllegalArgumentException("Current due date cannot be before its recurrence anchor.");
        }

        String interval = recurrence == null ? "" : recurrence.toLowerCase(Locale.ROOT);
        switch (interval) {
            case "weekly":
                return anchor.plusWeeks(ChronoUnit.WEEKS.between(anchor, currentDueDate) + 1);
            case "monthly":
                long monthsElapsed = ChronoUnit.MONTHS.between(YearMonth.from(anchor), YearMonth.from(currentDueDate));
                return anchor.plusMonths(monthsElapsed + 1);
            case "yearly":
                return anchor.plusYears((long) currentDueDate.getYear() - anchor.getYear() + 1);
            default:
                throw new IllegalArgumentException("Unsupported recurrence interval: " + recurrence);
        }
    }
}
