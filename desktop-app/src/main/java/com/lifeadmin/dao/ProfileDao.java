package com.lifeadmin.dao;

import com.lifeadmin.model.RollCheck;
import com.lifeadmin.model.StudentProfile;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

/** JDBC access to the {@code student_profiles} table (one row per student). */
public class ProfileDao {

    private final Connection conn;

    public ProfileDao(Database db) {
        this.conn = db.connection();
    }

    public Optional<StudentProfile> find(long userId) {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM student_profiles WHERE user_id = ?")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load profile", e);
        }
    }

    /** Inserts or replaces the whole profile row. */
    public void save(StudentProfile p) {
        String sql = """
                INSERT OR REPLACE INTO student_profiles
                  (user_id, full_name, hostel, mess_valid_from, mess_valid_to, photo_path, id_card_path,
                   id_card_name, id_card_size, id_card_uploaded_at, id_card_roll_check, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, p.getUserId());
            ps.setString(2, p.getFullName());
            ps.setString(3, p.getHostel());
            ps.setString(4, str(p.getMessValidFrom()));
            ps.setString(5, str(p.getMessValidTo()));
            ps.setString(6, str(p.getPhotoPath()));
            ps.setString(7, str(p.getIdCardPath()));
            ps.setString(8, p.getIdCardName());
            ps.setLong(9, p.getIdCardSize());
            ps.setString(10, str(p.getIdCardUploadedAt()));
            ps.setString(11, p.getIdCardRollCheck() == null ? null : p.getIdCardRollCheck().name());
            ps.setString(12, p.getUpdatedAt().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not save profile", e);
        }
    }

    private static String str(Object o) {
        return o == null ? null : o.toString();
    }

    private static StudentProfile map(ResultSet rs) throws SQLException {
        StudentProfile p = new StudentProfile(rs.getLong("user_id"));
        p.setFullName(rs.getString("full_name"));
        p.setHostel(rs.getString("hostel"));
        p.setMessValidFrom(date(rs.getString("mess_valid_from")));
        p.setMessValidTo(date(rs.getString("mess_valid_to")));
        p.setPhotoPath(path(rs.getString("photo_path")));
        p.setIdCardPath(path(rs.getString("id_card_path")));
        p.setIdCardName(rs.getString("id_card_name"));
        p.setIdCardSize(rs.getLong("id_card_size"));
        String uploaded = rs.getString("id_card_uploaded_at");
        p.setIdCardUploadedAt(uploaded == null ? null : LocalDateTime.parse(uploaded));
        String check = rs.getString("id_card_roll_check");
        p.setIdCardRollCheck(check == null ? null : RollCheck.valueOf(check));
        p.setUpdatedAt(LocalDateTime.parse(rs.getString("updated_at")));
        return p;
    }

    private static LocalDate date(String s) {
        return s == null ? null : LocalDate.parse(s);
    }

    private static Path path(String s) {
        return s == null ? null : Path.of(s);
    }
}
