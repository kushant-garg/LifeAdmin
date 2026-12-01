package com.lifeadmin.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** JDBC access to {@code chore_subtasks}. Every query joins chores so only the owner's rows are touched. */
public class SubtaskDao {

    /** One checklist item. */
    public record Subtask(long id, long choreId, String title, boolean done) {
    }

    private static final String OWNED = "chore_id IN (SELECT id FROM chores WHERE user_id = ?)";
    private final Connection conn;

    public SubtaskDao(Database db) {
        this.conn = db.connection();
    }

    public List<Subtask> list(long choreId, long userId) {
        List<Subtask> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, chore_id, title, done FROM chore_subtasks WHERE chore_id = ? AND " + OWNED + " ORDER BY id")) {
            ps.setLong(1, choreId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new Subtask(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getInt(4) == 1));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load the checklist", e);
        }
        return out;
    }

    public void add(long choreId, String title) {
        update("INSERT INTO chore_subtasks (chore_id, title) VALUES (?, ?)", choreId, title);
    }

    /** @return false if the item isn't this user's */
    public boolean setDone(long id, boolean done, long userId) {
        return update("UPDATE chore_subtasks SET done = ? WHERE id = ? AND " + OWNED, done ? 1 : 0, id, userId) == 1;
    }

    public boolean delete(long id, long userId) {
        return update("DELETE FROM chore_subtasks WHERE id = ? AND " + OWNED, id, userId) == 1;
    }

    private int update(String sql, Object... params) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update the checklist", e);
        }
    }
}
