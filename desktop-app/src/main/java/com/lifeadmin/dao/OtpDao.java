package com.lifeadmin.dao;

import com.lifeadmin.model.OtpCode;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;

/** JDBC access to the {@code otp_codes} table (at most one pending code per email). */
public class OtpDao {

    private final Connection conn;

    public OtpDao(Database db) {
        this.conn = db.connection();
    }

    /** Saves a new code for this email, replacing any older one. */
    public void save(OtpCode otp) {
        String sql = """
                INSERT OR REPLACE INTO otp_codes (email, roll_number, code_hash, expires_at, attempts, last_sent_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, otp.getEmail());
            ps.setString(2, otp.getRollNumber());
            ps.setString(3, otp.getCodeHash());
            ps.setString(4, otp.getExpiresAt().toString());
            ps.setInt(5, otp.getAttempts());
            ps.setString(6, otp.getLastSentAt().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not save sign-up code", e);
        }
    }

    public Optional<OtpCode> find(String email) {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM otp_codes WHERE email = ? COLLATE NOCASE")) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new OtpCode(
                        rs.getString("email"),
                        rs.getString("roll_number"),
                        rs.getString("code_hash"),
                        LocalDateTime.parse(rs.getString("expires_at")),
                        rs.getInt("attempts"),
                        LocalDateTime.parse(rs.getString("last_sent_at"))));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load sign-up code", e);
        }
    }

    public void incrementAttempts(String email) {
        execute("UPDATE otp_codes SET attempts = attempts + 1 WHERE email = ? COLLATE NOCASE", email);
    }

    /** Lets the user ask again straight away (used when sending the email failed). */
    public void clearCooldown(String email) {
        execute("UPDATE otp_codes SET last_sent_at = '2000-01-01T00:00' WHERE email = ? COLLATE NOCASE", email);
    }

    public void delete(String email) {
        execute("DELETE FROM otp_codes WHERE email = ? COLLATE NOCASE", email);
    }

    /** Removes codes that expired before {@code now}. */
    public int deleteExpired(LocalDateTime now) {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM otp_codes WHERE expires_at < ?")) {
            ps.setString(1, now.toString());
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not clean up sign-up codes", e);
        }
    }

    private void execute(String sql, String email) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update sign-up code", e);
        }
    }
}
