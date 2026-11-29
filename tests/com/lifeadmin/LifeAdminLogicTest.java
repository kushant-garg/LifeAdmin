package com.lifeadmin;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;

public class LifeAdminLogicTest {
    private static int testsRun;

    public static void main(String[] args) {
        monthlyRecurrenceKeepsTheOriginalDay();
        leapYearRecurrenceKeepsItsAnchor();
        weeklyRecurrenceAdvancesOneWeek();
        reminderSettingsRoundTripInDescendingOrder();
        remindersTriggerOnTheirSelectedDay();
        emptyReminderSettingsStayDisabled();
        choresKeepReminderSettingsAndRecurrenceAnchors();
        System.out.println("Passed " + testsRun + " LifeAdmin logic tests.");
    }

    private static void monthlyRecurrenceKeepsTheOriginalDay() {
        LocalDate anchor = LocalDate.of(2025, 1, 31);
        LocalDate february = RecurrenceSchedule.nextDueDate(anchor, anchor, "monthly");
        assertEquals(LocalDate.of(2025, 2, 28), february, "January 31 moves to February's last day");
        assertEquals(LocalDate.of(2025, 3, 31),
                RecurrenceSchedule.nextDueDate(anchor, february, "monthly"),
                "The next month returns to the original day");
    }

    private static void leapYearRecurrenceKeepsItsAnchor() {
        LocalDate anchor = LocalDate.of(2024, 2, 29);
        LocalDate first = RecurrenceSchedule.nextDueDate(anchor, anchor, "yearly");
        assertEquals(LocalDate.of(2025, 2, 28), first, "Leap-day recurrence adjusts in a non-leap year");
        assertEquals(LocalDate.of(2026, 2, 28),
                RecurrenceSchedule.nextDueDate(anchor, first, "yearly"),
                "Annual recurrence continues from the original date");
    }

    private static void weeklyRecurrenceAdvancesOneWeek() {
        LocalDate anchor = LocalDate.of(2026, 11, 1);
        assertEquals(anchor.plusWeeks(1), RecurrenceSchedule.nextDueDate(anchor, anchor, "weekly"),
                "Weekly recurrence advances seven days");
    }

    private static void reminderSettingsRoundTripInDescendingOrder() {
        assertEquals("30,7,1", ReminderSchedule.serializeDays(Arrays.asList(1, 30, 7, 7)),
                "Reminder settings are unique and ordered");
        assertEquals(Arrays.asList(30, 7, 1), ReminderSchedule.parseDays("1,30,7,7"),
                "Stored settings parse to unique offsets");
    }

    private static void remindersTriggerOnTheirSelectedDay() {
        LocalDate dueDate = LocalDate.of(2026, 12, 1);
        assertEquals(Arrays.asList(30), ReminderSchedule.dueOffsets(dueDate,
                        Arrays.asList(30, 7, 1), dueDate.minusDays(8)),
                "A 7-day reminder does not fire early");
        assertEquals(Arrays.asList(30, 7), ReminderSchedule.dueOffsets(dueDate,
                        Arrays.asList(30, 7, 1), dueDate.minusDays(7)),
                "The reminder fires on the selected date");
        assertEquals(Arrays.asList(30, 7, 1), ReminderSchedule.dueOffsets(dueDate,
                        Arrays.asList(30, 7, 1), dueDate),
                "All unshown reminders are eligible by the due date");
    }

    private static void emptyReminderSettingsStayDisabled() {
        assertEquals(Collections.emptyList(), ReminderSchedule.parseDays(""),
                "An empty selection means no reminders");
        assertEquals(Collections.emptyList(), ReminderSchedule.dueOffsets(LocalDate.now(),
                        Collections.emptyList(), LocalDate.now()),
                "No reminder is generated when none was selected");
    }

    private static void choresKeepReminderSettingsAndRecurrenceAnchors() {
        LocalDate anchor = LocalDate.of(2026, 1, 31);
        Chore chore = new Chore(1, "Renew", anchor, "Other", false, 1, "monthly",
                Arrays.asList(7, 1), anchor);
        assertEquals(Arrays.asList(7, 1), chore.getReminderDaysBefore(),
                "A chore retains its selected reminder dates");
        assertEquals(anchor, chore.getRecurrenceAnchorDate(),
                "A chore retains the original date for monthly recurrence");
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        testsRun++;
        if (!expected.equals(actual)) {
            throw new AssertionError(message + ": expected " + expected + " but was " + actual);
        }
    }
}
