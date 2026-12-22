package com.carerelay.repository;

import com.carerelay.model.PermissionRule;
import com.carerelay.model.RecordType;
import com.carerelay.model.Role;
import com.carerelay.util.DatabaseManager;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PermissionRepository {
    private final DatabaseManager db;

    public PermissionRepository(DatabaseManager db) {
        this.db = db;
    }

    public void upsert(PermissionRule rule) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO permission_rules (
                        id, person_id, role, record_type, can_view, can_acknowledge, can_edit, can_coordinate, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT(person_id, role, record_type) DO UPDATE SET
                        can_view = excluded.can_view,
                        can_acknowledge = excluded.can_acknowledge,
                        can_edit = excluded.can_edit,
                        can_coordinate = excluded.can_coordinate,
                        updated_at = excluded.updated_at
                    """)) {
                ps.setString(1, rule.id());
                ps.setString(2, rule.personId());
                ps.setString(3, rule.role().name());
                ps.setString(4, rule.recordType().name());
                ps.setInt(5, rule.canView() ? 1 : 0);
                ps.setInt(6, rule.canAcknowledge() ? 1 : 0);
                ps.setInt(7, rule.canEdit() ? 1 : 0);
                ps.setInt(8, rule.canCoordinate() ? 1 : 0);
                ps.setString(9, rule.updatedAt());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public Optional<PermissionRule> find(String personId, Role role, RecordType recordType) {
        return db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT * FROM permission_rules WHERE person_id = ? AND role = ? AND record_type = ?
                    """)) {
                ps.setString(1, personId);
                ps.setString(2, role.name());
                ps.setString(3, recordType.name());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    public List<PermissionRule> findByPersonId(String personId) {
        return db.inConnection(conn -> {
            List<PermissionRule> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT * FROM permission_rules
                    WHERE person_id = ?
                    ORDER BY record_type ASC, role ASC
                    """)) {
                ps.setString(1, personId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(map(rs));
                    }
                }
            }
            return list;
        });
    }

    private PermissionRule map(ResultSet rs) throws SQLException {
        return new PermissionRule(
                rs.getString("id"),
                rs.getString("person_id"),
                Role.valueOf(rs.getString("role")),
                RecordType.valueOf(rs.getString("record_type")),
                rs.getInt("can_view") == 1,
                rs.getInt("can_acknowledge") == 1,
                rs.getInt("can_edit") == 1,
                rs.getInt("can_coordinate") == 1,
                rs.getString("updated_at")
        );
    }
}
