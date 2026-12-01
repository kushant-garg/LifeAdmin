package com.lifeadmin.db;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Owns the JDBC connection to the LifeAdmin database and creates the schema.
 * The database is a single SQLite file, so there is no server to install.
 */
public class Database implements AutoCloseable {

    private static final String[] SCHEMA = {
        """
        CREATE TABLE IF NOT EXISTS chores (
            id           INTEGER PRIMARY KEY AUTOINCREMENT,
            title        TEXT    NOT NULL,
            description  TEXT    NOT NULL DEFAULT '',
            category     TEXT    NOT NULL DEFAULT 'General',
            due_date     TEXT    NOT NULL,
            status       TEXT    NOT NULL,
            recurrence   TEXT    NOT NULL DEFAULT 'NONE',
            created_at   TEXT    NOT NULL,
            completed_at TEXT
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS documents (
            id             INTEGER PRIMARY KEY AUTOINCREMENT,
            chore_id       INTEGER NOT NULL REFERENCES chores(id) ON DELETE CASCADE,
            original_name  TEXT    NOT NULL,
            stored_path    TEXT    NOT NULL,
            doc_type       TEXT    NOT NULL,
            extracted_date TEXT,
            ocr_text       TEXT,
            uploaded_at    TEXT    NOT NULL
        )
        """,
        "CREATE INDEX IF NOT EXISTS idx_chores_due ON chores(due_date)",
        "CREATE INDEX IF NOT EXISTS idx_documents_chore ON documents(chore_id)"
    };

    private final Connection connection;

    /** Opens (creating if needed) the database file at {@code file}. */
    public static Database open(Path file) throws SQLException {
        return new Database("jdbc:sqlite:" + file.toAbsolutePath());
    }

    /** A throwaway database that lives only in memory; used by the tests. */
    public static Database inMemory() throws SQLException {
        return new Database("jdbc:sqlite::memory:");
    }

    private Database(String url) throws SQLException {
        connection = DriverManager.getConnection(url);
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
            for (String sql : SCHEMA) {
                st.execute(sql);
            }
        }
    }

    public Connection connection() {
        return connection;
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
