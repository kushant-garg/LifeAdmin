package com.lifeadmin;

import java.sql.*;

public class Database {
    public static void createTable() {
        String sql = "CREATE TABLE IF NOT EXISTS chores (" +
                "id INT PRIMARY KEY AUTO_INCREMENT," +
                "title VARCHAR(255) NOT NULL," +
                "due_date VARCHAR(20) NOT NULL," +
                "category VARCHAR(100)," +
                "is_done INT DEFAULT 0," +
                "document_path VARCHAR(500)," +
                "user_id INT NOT NULL," +
                "recurrence VARCHAR(20) DEFAULT 'none'," +
                "reminder_days_before VARCHAR(100) NOT NULL DEFAULT '30,7,1'," +
                "recurrence_anchor_date VARCHAR(20)" +
                ")";
        try (Connection conn = DBConnection.connect();
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
            addColumnIfMissing(conn, stmt, "reminder_days_before",
                    "VARCHAR(100) NOT NULL DEFAULT '30,7,1'");
            addColumnIfMissing(conn, stmt, "recurrence_anchor_date", "VARCHAR(20)");
            stmt.executeUpdate("UPDATE chores SET recurrence_anchor_date = due_date WHERE recurrence_anchor_date IS NULL");
            stmt.execute("CREATE TABLE IF NOT EXISTS chore_subtasks (" +
                    "id INT PRIMARY KEY AUTO_INCREMENT," +
                    "chore_id INT NOT NULL," +
                    "title VARCHAR(255) NOT NULL," +
                    "is_done INT NOT NULL DEFAULT 0" +
                    ")");
            stmt.execute("CREATE TABLE IF NOT EXISTS reminder_log (" +
                    "chore_id INT NOT NULL," +
                    "days_before INT NOT NULL," +
                    "delivered_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                    "PRIMARY KEY (chore_id, days_before)" +
                    ")");
            System.out.println("Chores table ready.");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private static void addColumnIfMissing(Connection conn, Statement stmt, String column, String definition)
            throws SQLException {
        try (ResultSet columns = conn.getMetaData().getColumns(conn.getCatalog(), null, "chores", column)) {
            if (!columns.next()) {
                stmt.executeUpdate("ALTER TABLE chores ADD COLUMN " + column + " " + definition);
            }
        }
    }
}