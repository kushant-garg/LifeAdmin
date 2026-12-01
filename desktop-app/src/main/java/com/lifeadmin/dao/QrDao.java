package com.lifeadmin.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * JDBC access to the {@code qr_tokens} table. Only the SHA-256 hash of each
 * token is stored, so a copy of the database can't be used to fake a QR.
 */
public class QrDao {

    /** One issued QR token. */
    public record QrRecord(long userId, LocalDateTime createdAt, LocalDateTime expiresAt, boolean revoked) {
    }

    private final Connection conn;

    public QrDao(Database db) {
        this.conn = db.connection();
    }

    public void insert(String tokenHash, long userId, LocalDateTime createdAt, LocalDateTime expiresAt) {
        String sql = "INSERT INTO qr_tokens (token_hash, user_id, created_at, expires_at, revoked) VALUES (?, ?, ?, ?, 0)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tokenHash);
            ps.setLong(2, userId);
            ps.setString(3, createdAt.toString());
            ps.setString(4, expiresAt.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not save QR token", e);
        }
    }

    public Optional<QrRecord> find(String tokenHash) {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT user_id, created_at, expires_at, revoked FROM qr_tokens WHERE token_hash = ?")) {
            ps.setString(1, tokenHash);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new QrRecord(rs.getLong(1), LocalDateTime.parse(rs.getString(2)),
                        LocalDateTime.parse(rs.getString(3)), rs.getInt(4) == 1));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not look up QR token", e);
        }
    }

    /** Makes every earlier QR of this student stop working. */
    public int revokeAll(long userId) {
        try (PreparedStatement ps = conn.prepareStatement("UPDATE qr_tokens SET revoked = 1 WHERE user_id = ? AND revoked = 0")) {
            ps.setLong(1, userId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not cancel old QR codes", e);
        }
    }

    /** Housekeeping: forget tokens that expired before {@code cutoff}. */
    public int deleteExpiredBefore(LocalDateTime cutoff) {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM qr_tokens WHERE expires_at < ?")) {
            ps.setString(1, cutoff.toString());
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not clean up QR codes", e);
        }
    }
}
