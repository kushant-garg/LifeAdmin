package com.lifeadmin;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ChoreDAO {

    public void addChore(Chore chore, String documentPath) {
        try (Connection conn = DBConnection.connect()) {
            insertChore(conn, chore, documentPath);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void insertChore(Connection conn, Chore chore, String documentPath) throws SQLException {
        String sql = "INSERT INTO chores(title, due_date, category, is_done, document_path, user_id, recurrence, reminder_days_before, recurrence_anchor_date) VALUES(?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, chore.getTitle());
            ps.setString(2, chore.getDueDate().toString());
            ps.setString(3, chore.getCategory());
            ps.setInt(4, chore.isDone() ? 1 : 0);
            ps.setString(5, documentPath);
            ps.setInt(6, chore.getUserId());
            ps.setString(7, chore.getRecurrence());
            ps.setString(8, ReminderSchedule.serializeDays(chore.getReminderDaysBefore()));
            ps.setString(9, chore.getRecurrenceAnchorDate().toString());
            ps.executeUpdate();
        }
    }

    public List<Chore> getAllChores(int userId) {
        List<Chore> chores = new ArrayList<>();
        String sql = "SELECT * FROM chores WHERE user_id = ? ORDER BY due_date ASC";
        try (Connection conn = DBConnection.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) chores.add(mapRow(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return chores;
    }

    public List<Chore> getChoresDueSoon(int userId, int daysAhead) {
        List<Chore> chores = new ArrayList<>();
        String sql = "SELECT * FROM chores WHERE user_id = ? AND is_done = 0 AND due_date <= ? ORDER BY due_date ASC";
        try (Connection conn = DBConnection.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            LocalDate threshold = LocalDate.now().plusDays(daysAhead);
            ps.setString(2, threshold.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) chores.add(mapRow(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return chores;
    }

    public List<ChoreReminder> getPendingReminders(int userId, LocalDate today) {
        List<ChoreReminder> reminders = new ArrayList<>();
        Set<String> delivered = new HashSet<>();
        String deliveredSql = "SELECT chore_id, days_before FROM reminder_log " +
                "WHERE chore_id IN (SELECT id FROM chores WHERE user_id = ?)";
        String choresSql = "SELECT id, title, due_date, reminder_days_before FROM chores " +
                "WHERE user_id = ? AND is_done = 0";
        try (Connection conn = DBConnection.connect();
             PreparedStatement deliveredStatement = conn.prepareStatement(deliveredSql);
             PreparedStatement choresStatement = conn.prepareStatement(choresSql)) {
            deliveredStatement.setInt(1, userId);
            try (ResultSet rs = deliveredStatement.executeQuery()) {
                while (rs.next()) delivered.add(reminderKey(rs.getInt("chore_id"), rs.getInt("days_before")));
            }

            choresStatement.setInt(1, userId);
            try (ResultSet rs = choresStatement.executeQuery()) {
                while (rs.next()) {
                    int choreId = rs.getInt("id");
                    LocalDate dueDate = LocalDate.parse(rs.getString("due_date"));
                    List<Integer> dueOffsets = ReminderSchedule.dueOffsets(dueDate,
                            ReminderSchedule.parseDays(rs.getString("reminder_days_before")), today);
                    for (Integer daysBefore : dueOffsets) {
                        if (!delivered.contains(reminderKey(choreId, daysBefore))) {
                            reminders.add(new ChoreReminder(choreId, rs.getString("title"), dueDate, daysBefore));
                        }
                    }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return reminders;
    }

    public boolean recordReminderDelivered(int choreId, int daysBefore) {
        String sql = "INSERT IGNORE INTO reminder_log(chore_id, days_before) VALUES(?, ?)";
        try (Connection conn = DBConnection.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, choreId);
            ps.setInt(2, daysBefore);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    private String reminderKey(int choreId, int daysBefore) {
        return choreId + ":" + daysBefore;
    }

    private Chore mapRow(ResultSet rs) throws SQLException {
        String anchorDate = rs.getString("recurrence_anchor_date");
        return new Chore(
                rs.getInt("id"), rs.getString("title"),
                LocalDate.parse(rs.getString("due_date")),
                rs.getString("category"), rs.getInt("is_done") == 1,
                rs.getInt("user_id"), rs.getString("recurrence"),
                ReminderSchedule.parseDays(rs.getString("reminder_days_before")),
                anchorDate == null ? null : LocalDate.parse(anchorDate)
        );
    }

    public void completeChore(int id) {
        String selectSql = "SELECT * FROM chores WHERE id = ?";
        try (Connection conn = DBConnection.connect()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        Chore chore = mapRow(rs);
                        try (PreparedStatement update = conn.prepareStatement(
                                "UPDATE chores SET is_done = 1 WHERE id = ? AND is_done = 0")) {
                            update.setInt(1, id);
                            if (update.executeUpdate() == 1 && isRecurring(chore.getRecurrence())) {
                                LocalDate nextDate = RecurrenceSchedule.nextDueDate(
                                        chore.getRecurrenceAnchorDate(), chore.getDueDate(), chore.getRecurrence());
                                Chore nextCycle = new Chore(0, chore.getTitle(), nextDate,
                                        chore.getCategory(), false, chore.getUserId(), chore.getRecurrence(),
                                        chore.getReminderDaysBefore(), chore.getRecurrenceAnchorDate());
                                insertChore(conn, nextCycle, null);
                            }
                        }
                    }
                }
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException | RuntimeException e) {
            e.printStackTrace();
        }
    }

    private boolean isRecurring(String recurrence) {
        return recurrence != null && !recurrence.equalsIgnoreCase("none");
    }

    public void markDone(int id) {
        String sql = "UPDATE chores SET is_done = 1 WHERE id = ?";
        try (Connection conn = DBConnection.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public List<ChoreSubtask> getSubtasks(int choreId) {
        List<ChoreSubtask> subtasks = new ArrayList<>();
        String sql = "SELECT id, chore_id, title, is_done FROM chore_subtasks WHERE chore_id = ? ORDER BY id";
        try (Connection conn = DBConnection.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, choreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    subtasks.add(new ChoreSubtask(rs.getInt("id"), rs.getInt("chore_id"),
                            rs.getString("title"), rs.getInt("is_done") == 1));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return subtasks;
    }

    public void addSubtask(int choreId, String title) {
        String sql = "INSERT INTO chore_subtasks(chore_id, title) VALUES(?, ?)";
        try (Connection conn = DBConnection.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, choreId);
            ps.setString(2, title);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void setSubtaskDone(int subtaskId, int choreId, boolean done) {
        String sql = "UPDATE chore_subtasks SET is_done = ? WHERE id = ? AND chore_id = ?";
        try (Connection conn = DBConnection.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, done ? 1 : 0);
            ps.setInt(2, subtaskId);
            ps.setInt(3, choreId);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void deleteSubtask(int subtaskId, int choreId) {
        String sql = "DELETE FROM chore_subtasks WHERE id = ? AND chore_id = ?";
        try (Connection conn = DBConnection.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, subtaskId);
            ps.setInt(2, choreId);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void deleteChore(int id) {
        try (Connection conn = DBConnection.connect()) {
            conn.setAutoCommit(false);
            try (PreparedStatement subtasks = conn.prepareStatement("DELETE FROM chore_subtasks WHERE chore_id = ?");
                 PreparedStatement reminders = conn.prepareStatement("DELETE FROM reminder_log WHERE chore_id = ?");
                 PreparedStatement chore = conn.prepareStatement("DELETE FROM chores WHERE id = ?")) {
                subtasks.setInt(1, id);
                subtasks.executeUpdate();
                reminders.setInt(1, id);
                reminders.executeUpdate();
                chore.setInt(1, id);
                chore.executeUpdate();
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
