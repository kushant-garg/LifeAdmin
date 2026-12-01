package com.lifeadmin.dao;

import com.lifeadmin.model.Role;
import com.lifeadmin.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Optional;

/** JDBC access to the {@code users} table. */
public class UserDao {

    private static final String COLUMNS = "id, email, roll_number, name, password_hash, role, verified, created_at";

    private final Connection conn;

    public UserDao(Database db) {
        this.conn = db.connection();
    }

    public User insert(User u) {
        String sql = """
                INSERT INTO users (email, roll_number, name, password_hash, role, verified, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, u.getEmail());
            ps.setString(2, u.getRollNumber());
            ps.setString(3, u.getName());
            ps.setString(4, u.getPasswordHash());
            ps.setString(5, u.getRole().name());
            ps.setInt(6, u.isVerified() ? 1 : 0);
            ps.setString(7, u.getCreatedAt().toString());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    u.setId(keys.getLong(1));
                }
            }
            return u;
        } catch (SQLException e) {
            throw new DataAccessException("Could not save user", e);
        }
    }

    public Optional<User> findByEmail(String email) {
        return findOne("SELECT " + COLUMNS + " FROM users WHERE email = ? COLLATE NOCASE", email.trim());
    }

    public Optional<User> findByRollNumber(String rollNumber) {
        return findOne("SELECT " + COLUMNS + " FROM users WHERE roll_number = ? COLLATE NOCASE", rollNumber.trim());
    }

    public Optional<User> findById(long id) {
        return findOne("SELECT " + COLUMNS + " FROM users WHERE id = ?", id);
    }

    public int countByRole(Role role) {
        try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM users WHERE role = ?")) {
            ps.setString(1, role.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not count users", e);
        }
    }

    public void updatePasswordHash(long userId, String hash) {
        update("UPDATE users SET password_hash = ? WHERE id = ?", hash, userId);
    }

    public void setVerified(long userId, boolean verified) {
        update("UPDATE users SET verified = ? WHERE id = ?", verified ? 1 : 0, userId);
    }

    public void delete(long userId) {
        update("DELETE FROM users WHERE id = ?", userId);
    }

    private void update(String sql, Object... params) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update user", e);
        }
    }

    private Optional<User> findOne(String sql, Object... params) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load user", e);
        }
    }

    private static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
    }

    private static User map(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getLong("id"));
        u.setEmail(rs.getString("email"));
        u.setRollNumber(rs.getString("roll_number"));
        u.setName(rs.getString("name"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setRole(Role.valueOf(rs.getString("role")));
        u.setVerified(rs.getInt("verified") == 1);
        u.setCreatedAt(LocalDateTime.parse(rs.getString("created_at")));
        return u;
    }
}
