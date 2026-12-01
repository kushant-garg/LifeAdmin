package com.lifeadmin.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** A task the user has to do by a certain date, optionally repeating. */
public class Chore {

    private long id;
    private long ownerId;
    private String title;
    private String description = "";
    private String category = "General";
    private LocalDate dueDate;
    private ChoreStatus status = ChoreStatus.PENDING;
    private Recurrence recurrence = Recurrence.NONE;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime completedAt;

    public Chore() {
    }

    public Chore(String title, LocalDate dueDate) {
        this.title = title;
        this.dueDate = dueDate;
    }

    /** A copy with no id, used to schedule the next occurrence of a recurring chore. */
    public Chore copyForNextOccurrence(LocalDate nextDue) {
        Chore next = new Chore(title, nextDue);
        next.description = description;
        next.category = category;
        next.recurrence = recurrence;
        return next;
    }

    public boolean isCompleted() {
        return status == ChoreStatus.COMPLETED;
    }

    public boolean isOverdue(LocalDate today) {
        return !isCompleted() && dueDate.isBefore(today);
    }

    /** Days from {@code today} until the due date (negative when overdue). */
    public long daysUntilDue(LocalDate today) {
        return ChronoUnit.DAYS.between(today, dueDate);
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    /** The student who owns this chore. */
    public long getOwnerId() { return ownerId; }
    public void setOwnerId(long ownerId) { this.ownerId = ownerId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description == null ? "" : description; }

    public String getCategory() { return category; }
    public void setCategory(String category) {
        this.category = (category == null || category.isBlank()) ? "General" : category.trim();
    }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

    public ChoreStatus getStatus() { return status; }
    public void setStatus(ChoreStatus status) { this.status = status; }

    public Recurrence getRecurrence() { return recurrence; }
    public void setRecurrence(Recurrence recurrence) { this.recurrence = recurrence == null ? Recurrence.NONE : recurrence; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    /** Two saved chores are the same chore when their database ids match. */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Chore other && id > 0 && id == other.id;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(id);
    }

    @Override
    public String toString() {
        return title + " (due " + dueDate + ")";
    }
}
