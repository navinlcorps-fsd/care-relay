package com.carerelay.repository;

import com.carerelay.model.AuditEvent;
import com.carerelay.model.Role;
import com.carerelay.util.DatabaseManager;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Strictly append-only and read-only audit repository.
 * No update or delete operations are exposed for audit records.
 */
public class AuditRepository {
    private final DatabaseManager db;

    public AuditRepository(DatabaseManager db) {
        this.db = db;
    }

    public void append(AuditEvent event) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO audit_events (
                        id, person_id, person_name, actor_name, actor_role,
                        event_type, action, source_record_type, source_record_id,
                        before_ref, after_ref, summary, source_system, demo_data, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                ps.setString(1, event.id());
                ps.setString(2, event.personId());
                ps.setString(3, event.personName());
                ps.setString(4, event.actorName());
                ps.setString(5, event.actorRole().name());
                ps.setString(6, event.eventType());
                ps.setString(7, event.action());
                ps.setString(8, event.sourceRecordType());
                ps.setString(9, event.sourceRecordId());
                ps.setString(10, event.beforeRef());
                ps.setString(11, event.afterRef());
                ps.setString(12, event.summary());
                ps.setString(13, event.sourceSystem());
                ps.setInt(14, event.demoData() ? 1 : 0);
                ps.setString(15, event.createdAt());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public List<AuditEvent> findAll() {
        return query(null, null, null, null, null);
    }

    public List<AuditEvent> query(String personId, String eventType, LocalDate fromDate, LocalDate toDate, String searchText) {
        StringBuilder sql = new StringBuilder("SELECT * FROM audit_events WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (personId != null && !personId.isBlank()) {
            sql.append(" AND person_id = ?");
            params.add(personId);
        }
        if (eventType != null && !eventType.isBlank() && !"ALL".equalsIgnoreCase(eventType)) {
            sql.append(" AND event_type = ?");
            params.add(eventType);
        }
        if (fromDate != null) {
            sql.append(" AND created_at >= ?");
            params.add(fromDate + "T00:00:00");
        }
        if (toDate != null) {
            sql.append(" AND created_at < ?");
            params.add(toDate.plusDays(1) + "T00:00:00");
        }
        if (searchText != null && !searchText.isBlank()) {
            sql.append(" AND (summary LIKE ? ESCAPE '\\' COLLATE NOCASE OR action LIKE ? ESCAPE '\\' COLLATE NOCASE OR person_name LIKE ? ESCAPE '\\' COLLATE NOCASE OR actor_name LIKE ? ESCAPE '\\' COLLATE NOCASE)");
            String p = "%" + escapeLike(searchText.trim()) + "%";
            params.add(p);
            params.add(p);
            params.add(p);
            params.add(p);
        }
        sql.append(" ORDER BY created_at DESC, id DESC");

        return db.inConnection(conn -> {
            List<AuditEvent> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(map(rs));
                    }
                }
            }
            return list;
        });
    }

    private static String escapeLike(String input) {
        return input.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private AuditEvent map(ResultSet rs) throws SQLException {
        return new AuditEvent(
                rs.getString("id"),
                rs.getString("person_id"),
                rs.getString("person_name"),
                rs.getString("actor_name"),
                Role.valueOf(rs.getString("actor_role")),
                rs.getString("event_type"),
                rs.getString("action"),
                rs.getString("source_record_type"),
                rs.getString("source_record_id"),
                rs.getString("before_ref"),
                rs.getString("after_ref"),
                rs.getString("summary"),
                rs.getString("source_system"),
                rs.getInt("demo_data") == 1,
                rs.getString("created_at")
        );
    }
}
