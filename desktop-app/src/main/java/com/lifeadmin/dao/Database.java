package com.lifeadmin.dao;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Owns the JDBC connection to the LifeAdmin database, creates the tables,
 * and upgrades databases made by older versions of the app.
 * The connection details come from config.properties (see Config).
 */
public class Database implements AutoCloseable {

    private static final String[] SCHEMA = {
        """
        CREATE TABLE IF NOT EXISTS users (
            id            INTEGER PRIMARY KEY AUTOINCREMENT,
            email         TEXT    NOT NULL UNIQUE COLLATE NOCASE,
            roll_number   TEXT    UNIQUE,
            name          TEXT,
            password_hash TEXT    NOT NULL,
            role          TEXT    NOT NULL CHECK (role IN ('STUDENT', 'AUTHORITY')),
            verified      INTEGER NOT NULL DEFAULT 0,
            created_at    TEXT    NOT NULL
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS chores (
            id           INTEGER PRIMARY KEY AUTOINCREMENT,
            user_id      INTEGER REFERENCES users(id) ON DELETE CASCADE,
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
        """
        CREATE TABLE IF NOT EXISTS otp_codes (
            email        TEXT    PRIMARY KEY COLLATE NOCASE,
            roll_number  TEXT    NOT NULL,
            code_hash    TEXT    NOT NULL,
            expires_at   TEXT    NOT NULL,
            attempts     INTEGER NOT NULL DEFAULT 0,
            last_sent_at TEXT    NOT NULL
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS student_profiles (
            user_id              INTEGER PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
            full_name            TEXT,
            hostel               TEXT,
            mess_valid_from      TEXT,
            mess_valid_to        TEXT,
            photo_path           TEXT,
            id_card_path         TEXT,
            id_card_name         TEXT,
            id_card_size         INTEGER,
            id_card_uploaded_at  TEXT,
            id_card_roll_check   TEXT,
            updated_at           TEXT NOT NULL
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS qr_tokens (
            token_hash TEXT    PRIMARY KEY,
            user_id    INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            created_at TEXT    NOT NULL,
            expires_at TEXT    NOT NULL,
            revoked    INTEGER NOT NULL DEFAULT 0
        )
        """,
        "CREATE INDEX IF NOT EXISTS idx_qr_user ON qr_tokens(user_id)",
        """
        CREATE TABLE IF NOT EXISTS scan_log (
            id         INTEGER PRIMARY KEY AUTOINCREMENT,
            scanner_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
            student_id INTEGER REFERENCES users(id) ON DELETE SET NULL,
            scanned_at TEXT    NOT NULL,
            result     TEXT    NOT NULL
        )
        """,
        "CREATE INDEX IF NOT EXISTS idx_scan_log_time ON scan_log(scanned_at)",
        """
        CREATE TABLE IF NOT EXISTS chore_subtasks (
            id       INTEGER PRIMARY KEY AUTOINCREMENT,
            chore_id INTEGER NOT NULL REFERENCES chores(id) ON DELETE CASCADE,
            title    TEXT    NOT NULL,
            done     INTEGER NOT NULL DEFAULT 0
        )
        """,
        "CREATE INDEX IF NOT EXISTS idx_chores_due ON chores(due_date)",
        "CREATE INDEX IF NOT EXISTS idx_documents_chore ON documents(chore_id)"
    };

    /** Run after SCHEMA, once older databases have been upgraded. */
    private static final String[] INDEXES_AFTER_MIGRATION = {
        "CREATE INDEX IF NOT EXISTS idx_chores_user ON chores(user_id)"
    };

    private final Connection connection;

    /** Opens the database at a JDBC URL (from config.properties). User/password may be empty for SQLite. */
    public static Database open(String url, String user, String password) throws SQLException {
        Connection c = (user == null || user.isBlank())
                ? DriverManager.getConnection(url)
                : DriverManager.getConnection(url, user, password);
        return new Database(c);
    }

    /** Opens (creating if needed) a SQLite database file. */
    public static Database open(Path file) throws SQLException {
        return open("jdbc:sqlite:" + file.toAbsolutePath(), null, null);
    }

    /** A throwaway database that lives only in memory; used by the tests. */
    public static Database inMemory() throws SQLException {
        return open("jdbc:sqlite::memory:", null, null);
    }

    private Database(Connection connection) throws SQLException {
        this.connection = connection;
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
            for (String sql : SCHEMA) {
                st.execute(sql);
            }
            migrate(st);
            for (String sql : INDEXES_AFTER_MIGRATION) {
                st.execute(sql);
            }
        }
    }

    /** Upgrades a database created before user accounts existed. */
    private void migrate(Statement st) throws SQLException {
        if (!hasColumn("chores", "user_id")) {
            // Old chores get no owner; the first student account on this PC claims them.
            st.execute("ALTER TABLE chores ADD COLUMN user_id INTEGER REFERENCES users(id) ON DELETE CASCADE");
        }
    }

    private boolean hasColumn(String table, String column) throws SQLException {
        try (ResultSet rs = connection.getMetaData().getColumns(null, null, table, column)) {
            return rs.next();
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
