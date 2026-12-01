package com.lifeadmin.db;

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

/** JDBC access to the {@code chores} table. */
public class ChoreDao {

    private static final String COLUMNS =
            "id, title, description, category, due_date, status, recurrence, created_at, completed_at";

    private final Connection conn;

    public ChoreDao(Database db) {
        this.conn = db.connection();
    }

    public Chore insert(Chore chore) {
        String sql = """
                INSERT INTO chores (title, description, category, due_date, status, recurrence, created_at, completed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, chore);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    chore.setId(keys.getLong(1));
                }
            }
            return chore;
        } catch (SQLException e) {
            throw new DataAccessException("Could not save chore", e);
        }
    }

    public void update(Chore chore) {
        String sql = """
                UPDATE chores SET title = ?, description = ?, category = ?, due_date = ?, status = ?,
                                  recurrence = ?, created_at = ?, completed_at = ?
                WHERE id = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, chore);
            ps.setLong(9, chore.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update chore", e);
        }
    }

    public void delete(long id) {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM chores WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete chore", e);
        }
    }

    public Optional<Chore> findById(long id) {
        try (PreparedStatement ps = conn.prepareStatement("SELECT " + COLUMNS + " FROM chores WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load chore", e);
        }
    }

    /** All chores, soonest due first. */
    public List<Chore> findAll() {
        return query("SELECT " + COLUMNS + " FROM chores ORDER BY due_date, id");
    }

    /** Chores whose title, description or category contains {@code keyword} (case-insensitive). */
    public List<Chore> search(String keyword) {
        String sql = "SELECT " + COLUMNS + " FROM chores "
                + "WHERE title LIKE ? OR description LIKE ? OR category LIKE ? ORDER BY due_date, id";
        String like = "%" + keyword.trim() + "%";
        return query(sql, like, like, like);
    }

    /** Distinct categories in use, for the category picker. */
    public List<String> categories() {
        List<String> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT DISTINCT category FROM chores ORDER BY category");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(rs.getString(1));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load categories", e);
        }
        return result;
    }

    private List<Chore> query(String sql, String... params) {
        List<Chore> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setString(i + 1, params[i]);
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
