package com.lifeadmin;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

public final class ReminderSchedule {
    public static final List<Integer> DEFAULT_DAYS_BEFORE =
            Collections.unmodifiableList(Arrays.asList(30, 7, 1));

    private ReminderSchedule() {
    }

    public static String serializeDays(List<Integer> daysBefore) {
        TreeSet<Integer> sorted = new TreeSet<>(Collections.reverseOrder());
        for (Integer days : daysBefore) {
            if (days == null || days < 0 || days > 365) {
                throw new IllegalArgumentException("Reminder days must be between 0 and 365.");
            }
            sorted.add(days);
        }

        StringBuilder result = new StringBuilder();
        for (Integer days : sorted) {
            if (result.length() > 0) result.append(',');
            result.append(days);
        }
        return result.toString();
    }

    public static List<Integer> parseDays(String value) {
        if (value == null) return DEFAULT_DAYS_BEFORE;
        if (value.trim().isEmpty()) return Collections.emptyList();

        List<Integer> days = new ArrayList<>();
        for (String part : value.split(",")) {
            try {
                int parsed = Integer.parseInt(part.trim());
                if (parsed < 0 || parsed > 365) {
                    throw new IllegalArgumentException("Reminder days must be between 0 and 365.");
                }
                if (!days.contains(parsed)) days.add(parsed);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid reminder schedule: " + value, e);
            }
        }
        days.sort(Collections.reverseOrder());
        return Collections.unmodifiableList(days);
    }

    public static List<Integer> dueOffsets(LocalDate dueDate, List<Integer> daysBefore, LocalDate today) {
        List<Integer> due = new ArrayList<>();
        for (Integer days : daysBefore) {
            if (!today.isBefore(dueDate.minusDays(days))) due.add(days);
        }
        return Collections.unmodifiableList(due);
    }
}
