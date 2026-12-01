package com.lifeadmin.db;

import com.lifeadmin.model.Document;
import com.lifeadmin.model.DocumentType;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** JDBC access to the {@code documents} table (metadata only; files live on disk). */
public class DocumentDao {

    private final Connection conn;

    public DocumentDao(Database db) {
        this.conn = db.connection();
    }

    public Document insert(Document doc) {
        String sql = """
                INSERT INTO documents (chore_id, original_name, stored_path, doc_type, extracted_date, ocr_text, uploaded_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, doc.getChoreId());
            ps.setString(2, doc.getOriginalName());
            ps.setString(3, doc.getStoredPath().toString());
            ps.setString(4, doc.getType().name());
            ps.setString(5, doc.getExtractedDate() == null ? null : doc.getExtractedDate().toString());
            ps.setString(6, doc.getOcrText());
            ps.setString(7, doc.getUploadedAt().toString());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    doc.setId(keys.getLong(1));
                }
            }
            return doc;
        } catch (SQLException e) {
            throw new DataAccessException("Could not save document", e);
        }
    }

    public void delete(long id) {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM documents WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete document", e);
        }
    }

    public List<Document> findByChore(long choreId) {
        List<Document> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM documents WHERE chore_id = ? ORDER BY uploaded_at")) {
            ps.setLong(1, choreId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load documents", e);
        }
        return result;
    }

    /** Number of documents per chore id, for the dashboard's paperclip column. */
    public Map<Long, Integer> countsByChore() {
        Map<Long, Integer> counts = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT chore_id, COUNT(*) FROM documents GROUP BY chore_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                counts.put(rs.getLong(1), rs.getInt(2));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not count documents", e);
        }
        return counts;
    }

    private static Document map(ResultSet rs) throws SQLException {
        Document d = new Document();
        d.setId(rs.getLong("id"));
        d.setChoreId(rs.getLong("chore_id"));
        d.setOriginalName(rs.getString("original_name"));
        d.setStoredPath(Path.of(rs.getString("stored_path")));
        d.setType(DocumentType.valueOf(rs.getString("doc_type")));
        String extracted = rs.getString("extracted_date");
        d.setExtractedDate(extracted == null ? null : LocalDate.parse(extracted));
        d.setOcrText(rs.getString("ocr_text"));
        d.setUploadedAt(LocalDateTime.parse(rs.getString("uploaded_at")));
        return d;
    }
}
