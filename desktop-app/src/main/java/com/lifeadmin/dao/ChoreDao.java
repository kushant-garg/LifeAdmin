package com.lifeadmin.dao;

import com.lifeadmin.model.Chore;
import com.lifeadmin.model.ChoreStatus;
import com.lifeadmin.model.Recurrence;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC access to the {@code chores} table. Every method takes the owner's
 * user id and only ever touches that user's rows, so one student can never
 * read or change another student's chores.
 */
public class ChoreDao {

    private static final String COLUMNS =
            "id, user_id, title, description, category, due_date, status, recurrence, created_at, completed_at";

    private final Connection conn;

    public ChoreDao(Database db) {
        this.conn = db.connection();
    }

    public Chore insert(Chore chore, long userId) {
        String sql = """
                INSERT INTO chores (title, description, category, due_date, status, recurrence, created_at,
                                    completed_at, user_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, chore);
            ps.setLong(9, userId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    chore.setId(keys.getLong(1));
                }
            }
            chore.setOwnerId(userId);
            return chore;
        } catch (SQLException e) {
            throw new DataAccessException("Could not save chore", e);
        }
    }

    /** @return false if the chore does not exist or belongs to someone else */
    public boolean update(Chore chore, long userId) {
        String sql = """
                UPDATE chores SET title = ?, description = ?, category = ?, due_date = ?, status = ?,
                                  recurrence = ?, created_at = ?, completed_at = ?
                WHERE id = ? AND user_id = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, chore);
            ps.setLong(9, chore.getId());
            ps.setLong(10, userId);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DataAccessException("Could not update chore", e);
        }
    }

    /** @return false if the chore does not exist or belongs to someone else */
    public boolean delete(long id, long userId) {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM chores WHERE id = ? AND user_id = ?")) {
            ps.setLong(1, id);
            ps.setLong(2, userId);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete chore", e);
        }
    }

    public Optional<Chore> findById(long id, long userId) {
        List<Chore> found = query("SELECT " + COLUMNS + " FROM chores WHERE id = ? AND user_id = ?", id, userId);
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    /** All of a user's chores, soonest due first. */
    public List<Chore> findAll(long userId) {
        return query("SELECT " + COLUMNS + " FROM chores WHERE user_id = ? ORDER BY due_date, id", userId);
    }

    /** A user's chores whose title, description or category contains {@code keyword} (case-insensitive). */
    public List<Chore> search(long userId, String keyword) {
        String sql = "SELECT " + COLUMNS + " FROM chores WHERE user_id = ? "
                + "AND (title LIKE ? OR description LIKE ? OR category LIKE ?) ORDER BY due_date, id";
        String like = "%" + keyword.trim() + "%";
        return query(sql, userId, like, like, like);
    }

    /** Distinct categories a user has used, for the category picker. */
    public List<String> categories(long userId) {
        List<String> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT DISTINCT category FROM chores WHERE user_id = ? ORDER BY category")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(rs.getString(1));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load categories", e);
        }
        return result;
    }

    /** Gives chores left over from before accounts existed (no owner) to {@code userId}. */
    public int claimUnowned(long userId) {
        try (PreparedStatement ps = conn.prepareStatement("UPDATE chores SET user_id = ? WHERE user_id IS NULL")) {
            ps.setLong(1, userId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not assign old chores", e);
        }
    }

    /** Moves all chores from one user to another (used when a placeholder account is replaced). */
    public int transferAll(long fromUserId, long toUserId) {
        try (PreparedStatement ps = conn.prepareStatement("UPDATE chores SET user_id = ? WHERE user_id = ?")) {
            ps.setLong(1, toUserId);
            ps.setLong(2, fromUserId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not move chores", e);
        }
    }

    private List<Chore> query(String sql, Object... params) {
        List<Chore> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load chores", e);
        }
        return result;
    }

    private static void bind(PreparedStatement ps, Chore c) throws SQLException {
        ps.setString(1, c.getTitle());
        ps.setString(2, c.getDescription());
        ps.setString(3, c.getCategory());
        ps.setString(4, c.getDueDate().toString());
        ps.setString(5, c.getStatus().name());
        ps.setString(6, c.getRecurrence().name());
        ps.setString(7, c.getCreatedAt().toString());
        ps.setString(8, c.getCompletedAt() == null ? null : c.getCompletedAt().toString());
    }

    private static Chore map(ResultSet rs) throws SQLException {
        Chore c = new Chore();
        c.setId(rs.getLong("id"));
        c.setOwnerId(rs.getLong("user_id"));
        c.setTitle(rs.getString("title"));
        c.setDescription(rs.getString("description"));
        c.setCategory(rs.getString("category"));
        c.setDueDate(LocalDate.parse(rs.getString("due_date")));
        c.setStatus(ChoreStatus.valueOf(rs.getString("status")));
        c.setRecurrence(Recurrence.valueOf(rs.getString("recurrence")));
        c.setCreatedAt(LocalDateTime.parse(rs.getString("created_at")));
        String completed = rs.getString("completed_at");
        c.setCompletedAt(completed == null ? null : LocalDateTime.parse(completed));
        return c;
    }
}
