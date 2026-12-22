package com.carerelay.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseManager {
    private final Path dbPath;
    private final String jdbcUrl;
    private final ThreadLocal<Connection> txConnection = new ThreadLocal<>();

    public DatabaseManager() {
        this(defaultDbPath());
    }

    public DatabaseManager(Path dbPath) {
        this.dbPath = dbPath;
        this.jdbcUrl = "jdbc:sqlite:" + dbPath.toAbsolutePath();
    }

    public static Path defaultDataDirectory() {
        String custom = System.getProperty("carerelay.data.dir");
        if (custom != null && !custom.isBlank()) {
            return Paths.get(custom.trim());
        }
        return Paths.get(System.getProperty("user.home"), ".carerelay");
    }

    public static Path defaultDbPath() {
        return defaultDataDirectory().resolve("carerelay.db");
    }

    public Path getDbPath() {
        return dbPath;
    }

    public void initialize() {
        try {
            if (dbPath.getParent() != null) {
                Files.createDirectories(dbPath.getParent());
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to create local data directory: " + dbPath.getParent(), ex);
        }

        try (Connection conn = openRawConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
            stmt.execute("PRAGMA journal_mode = WAL;");
            createSchema(stmt);
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to initialize SQLite database.", ex);
        }
    }

    private Connection openRawConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
            stmt.execute("PRAGMA busy_timeout = 5000;");
        }
        return conn;
    }

    public <T> T inConnection(SqlFunction<Connection, T> action) {
        Connection active = txConnection.get();
        if (active != null) {
            try {
                return action.apply(active);
            } catch (SQLException ex) {
                throw new IllegalStateException("Database operation failed: " + ex.getMessage(), ex);
            }
        }
        try (Connection conn = openRawConnection()) {
            return action.apply(conn);
        } catch (SQLException ex) {
            throw new IllegalStateException("Database operation failed: " + ex.getMessage(), ex);
        }
    }

    public <T> T inTransaction(SqlFunction<Connection, T> action) {
        Connection active = txConnection.get();
        if (active != null) {
            try {
                return action.apply(active);
            } catch (SQLException ex) {
                throw new IllegalStateException("Database transaction failed: " + ex.getMessage(), ex);
            }
        }
        try (Connection conn = openRawConnection()) {
            conn.setAutoCommit(false);
            txConnection.set(conn);
            try {
                T result = action.apply(conn);
                conn.commit();
                return result;
            } catch (RuntimeException | Error ex) {
                rollbackQuietly(conn);
                throw ex;
            } catch (SQLException ex) {
                rollbackQuietly(conn);
                throw new IllegalStateException("Database transaction failed: " + ex.getMessage(), ex);
            } finally {
                txConnection.remove();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to open database transaction.", ex);
        }
    }

    public void runInTransaction(SqlConsumer<Connection> action) {
        inTransaction(conn -> {
            action.accept(conn);
            return null;
        });
    }

    private void rollbackQuietly(Connection conn) {
        try {
            conn.rollback();
        } catch (SQLException ignored) {
        }
    }

    private void createSchema(Statement stmt) throws SQLException {
        stmt.execute("""
                CREATE TABLE IF NOT EXISTS app_meta (
                    meta_key TEXT PRIMARY KEY,
                    meta_value TEXT NOT NULL
                )
                """);

        stmt.execute("""
                CREATE TABLE IF NOT EXISTS people (
                    id TEXT PRIMARY KEY,
                    full_name TEXT NOT NULL,
                    relationship_tag TEXT NOT NULL,
                    preferred_contact_method TEXT NOT NULL,
                    preferred_language TEXT NOT NULL,
                    home_contact_window TEXT NOT NULL,
                    accessibility_note TEXT NOT NULL,
                    primary_clinic_ref TEXT NOT NULL,
                    next_appointment_label TEXT NOT NULL,
                    demo_data INTEGER NOT NULL DEFAULT 1,
                    created_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL
                )
                """);

        stmt.execute("""
                CREATE TABLE IF NOT EXISTS care_circle_members (
                    id TEXT PRIMARY KEY,
                    person_id TEXT NOT NULL,
                    member_name TEXT NOT NULL,
                    role TEXT NOT NULL,
                    relationship_label TEXT NOT NULL,
                    contact_preference TEXT NOT NULL,
                    active INTEGER NOT NULL DEFAULT 1,
                    FOREIGN KEY (person_id) REFERENCES people(id) ON DELETE CASCADE
                )
                """);

        stmt.execute("""
                CREATE TABLE IF NOT EXISTS care_plan_versions (
                    id TEXT PRIMARY KEY,
                    person_id TEXT NOT NULL,
                    version_number INTEGER NOT NULL,
                    title TEXT NOT NULL,
                    source TEXT NOT NULL,
                    author_name TEXT NOT NULL,
                    author_role TEXT NOT NULL,
                    daily_support_section TEXT NOT NULL,
                    appointments_section TEXT NOT NULL,
                    contacts_section TEXT NOT NULL,
                    additional_notes TEXT NOT NULL,
                    change_summary TEXT NOT NULL,
                    demo_data INTEGER NOT NULL DEFAULT 1,
                    created_at TEXT NOT NULL,
                    UNIQUE (person_id, version_number),
                    FOREIGN KEY (person_id) REFERENCES people(id) ON DELETE CASCADE
                )
                """);

        stmt.execute("""
                CREATE TABLE IF NOT EXISTS care_plan_acknowledgements (
                    id TEXT PRIMARY KEY,
                    plan_version_id TEXT NOT NULL,
                    person_id TEXT NOT NULL,
                    member_id TEXT NOT NULL,
                    member_name TEXT NOT NULL,
                    member_role TEXT NOT NULL,
                    acknowledged INTEGER NOT NULL DEFAULT 0,
                    note TEXT NOT NULL,
                    acknowledged_at TEXT,
                    UNIQUE (plan_version_id, member_id),
                    FOREIGN KEY (plan_version_id) REFERENCES care_plan_versions(id) ON DELETE CASCADE,
                    FOREIGN KEY (person_id) REFERENCES people(id) ON DELETE CASCADE
                )
                """);

        stmt.execute("""
                CREATE TABLE IF NOT EXISTS medication_handoffs (
                    id TEXT PRIMARY KEY,
                    person_id TEXT NOT NULL,
                    medication_label TEXT NOT NULL,
                    source TEXT NOT NULL,
                    received_at TEXT NOT NULL,
                    effective_date TEXT NOT NULL,
                    prior_instruction TEXT NOT NULL,
                    updated_instruction TEXT NOT NULL,
                    status TEXT NOT NULL,
                    clarification_note TEXT NOT NULL,
                    acknowledged_by TEXT,
                    acknowledged_at TEXT,
                    shared_with_home_by TEXT,
                    shared_with_home_at TEXT,
                    demo_data INTEGER NOT NULL DEFAULT 1,
                    updated_at TEXT NOT NULL,
                    FOREIGN KEY (person_id) REFERENCES people(id) ON DELETE CASCADE
                )
                """);

        stmt.execute("""
                CREATE TABLE IF NOT EXISTS handoff_comments (
                    id TEXT PRIMARY KEY,
                    handoff_id TEXT NOT NULL,
                    author_name TEXT NOT NULL,
                    author_role TEXT NOT NULL,
                    comment_text TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    FOREIGN KEY (handoff_id) REFERENCES medication_handoffs(id) ON DELETE CASCADE
                )
                """);

        stmt.execute("""
                CREATE TABLE IF NOT EXISTS follow_ups (
                    id TEXT PRIMARY KEY,
                    person_id TEXT NOT NULL,
                    title TEXT NOT NULL,
                    clinic_source TEXT NOT NULL,
                    request_description TEXT NOT NULL,
                    owner_name TEXT NOT NULL,
                    owner_role TEXT NOT NULL,
                    due_date TEXT NOT NULL,
                    contact_method TEXT NOT NULL,
                    status TEXT NOT NULL,
                    confirmation_details TEXT NOT NULL,
                    latest_outreach_note TEXT NOT NULL,
                    demo_data INTEGER NOT NULL DEFAULT 1,
                    created_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL,
                    FOREIGN KEY (person_id) REFERENCES people(id) ON DELETE CASCADE
                )
                """);

        stmt.execute("""
                CREATE TABLE IF NOT EXISTS follow_up_outreach (
                    id TEXT PRIMARY KEY,
                    follow_up_id TEXT NOT NULL,
                    actor_name TEXT NOT NULL,
                    actor_role TEXT NOT NULL,
                    channel TEXT NOT NULL,
                    summary TEXT NOT NULL,
                    response_note TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    FOREIGN KEY (follow_up_id) REFERENCES follow_ups(id) ON DELETE CASCADE
                )
                """);

        stmt.execute("""
                CREATE TABLE IF NOT EXISTS permission_rules (
                    id TEXT PRIMARY KEY,
                    person_id TEXT NOT NULL,
                    role TEXT NOT NULL,
                    record_type TEXT NOT NULL,
                    can_view INTEGER NOT NULL DEFAULT 1,
                    can_acknowledge INTEGER NOT NULL DEFAULT 0,
                    can_edit INTEGER NOT NULL DEFAULT 0,
                    can_coordinate INTEGER NOT NULL DEFAULT 0,
                    updated_at TEXT NOT NULL,
                    UNIQUE (person_id, role, record_type),
                    FOREIGN KEY (person_id) REFERENCES people(id) ON DELETE CASCADE
                )
                """);

        stmt.execute("""
                CREATE TABLE IF NOT EXISTS audit_events (
                    id TEXT PRIMARY KEY,
                    person_id TEXT,
                    person_name TEXT NOT NULL,
                    actor_name TEXT NOT NULL,
                    actor_role TEXT NOT NULL,
                    event_type TEXT NOT NULL,
                    action TEXT NOT NULL,
                    source_record_type TEXT NOT NULL,
                    source_record_id TEXT NOT NULL,
                    before_ref TEXT NOT NULL,
                    after_ref TEXT NOT NULL,
                    summary TEXT NOT NULL,
                    source_system TEXT NOT NULL,
                    demo_data INTEGER NOT NULL DEFAULT 1,
                    created_at TEXT NOT NULL
                )
                """);

        stmt.execute("CREATE INDEX IF NOT EXISTS idx_circle_person ON care_circle_members(person_id)");
        stmt.execute("CREATE INDEX IF NOT EXISTS idx_plans_person ON care_plan_versions(person_id, version_number DESC)");
        stmt.execute("CREATE INDEX IF NOT EXISTS idx_ack_plan ON care_plan_acknowledgements(plan_version_id)");
        stmt.execute("CREATE INDEX IF NOT EXISTS idx_handoff_person ON medication_handoffs(person_id, status)");
        stmt.execute("CREATE INDEX IF NOT EXISTS idx_followup_person ON follow_ups(person_id, status, due_date)");
        stmt.execute("CREATE INDEX IF NOT EXISTS idx_audit_person_time ON audit_events(person_id, created_at DESC)");
        stmt.execute("CREATE INDEX IF NOT EXISTS idx_audit_time ON audit_events(created_at DESC)");
    }

    @FunctionalInterface
    public interface SqlFunction<T, R> {
        R apply(T t) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlConsumer<T> {
        void accept(T t) throws SQLException;
    }
}
