package com.lifeadmin.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** JDBC access to the {@code scan_log} table: one row per scan. */
public class ScanLogDao {

    /** One row of the history, with the names already looked up. */
    public record Entry(long id, LocalDateTime scannedAt, String result, Long studentId, String studentName,
                        String studentRoll, long scannerId, String scannerName) {
    }

    private final Connection conn;

    public ScanLogDao(Database db) {
        this.conn = db.connection();
    }

    public void insert(long scannerId, Long studentId, LocalDateTime scannedAt, String result) {
        String sql = "INSERT INTO scan_log (scanner_id, student_id, scanned_at, result) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, scannerId);
            if (studentId == null) {
                ps.setNull(2, Types.INTEGER);
            } else {
                ps.setLong(2, studentId);
            }
            ps.setString(3, scannedAt.toString());
            ps.setString(4, result);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not write the scan log", e);
        }
    }

    /**
     * Most recent scans first.
     *
     * @param scannerId only this authority's scans, or null for everyone's
     */
    public List<Entry> recent(Long scannerId, int limit) {
        String sql = """
                SELECT l.id, l.scanned_at, l.result, l.student_id, p.full_name, s.roll_number,
                       l.scanner_id, COALESCE(g.name, g.email)
                FROM scan_log l
                JOIN users g ON g.id = l.scanner_id
                LEFT JOIN users s ON s.id = l.student_id
                LEFT JOIN student_profiles p ON p.user_id = l.student_id
                WHERE (? IS NULL OR l.scanner_id = ?)
                ORDER BY l.scanned_at DESC, l.id DESC
                LIMIT ?
                """;
        List<Entry> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (scannerId == null) {
                ps.setNull(1, Types.INTEGER);
                ps.setNull(2, Types.INTEGER);
            } else {
                ps.setLong(1, scannerId);
                ps.setLong(2, scannerId);
            }
            ps.setInt(3, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long sid = rs.getLong(4);
                    Long student = rs.wasNull() ? null : sid;
                    out.add(new Entry(rs.getLong(1), LocalDateTime.parse(rs.getString(2)), rs.getString(3), student,
                            rs.getString(5), rs.getString(6), rs.getLong(7), rs.getString(8)));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load the scan log", e);
        }
        return out;
    }
}
