package com.carerelay.repository;

import com.carerelay.model.CareCircleMember;
import com.carerelay.model.Role;
import com.carerelay.util.DatabaseManager;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CareCircleRepository {
    private final DatabaseManager db;

    public CareCircleRepository(DatabaseManager db) {
        this.db = db;
    }

    public void insert(CareCircleMember member) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO care_circle_members (
                        id, person_id, member_name, role, relationship_label, contact_preference, active
                    ) VALUES (?, ?, ?, ?, ?, ?, ?)
                    """)) {
                ps.setString(1, member.id());
                ps.setString(2, member.personId());
                ps.setString(3, member.memberName());
                ps.setString(4, member.role().name());
                ps.setString(5, member.relationshipLabel());
                ps.setString(6, member.contactPreference());
                ps.setInt(7, member.active() ? 1 : 0);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public List<CareCircleMember> findByPersonId(String personId) {
        return db.inConnection(conn -> {
            List<CareCircleMember> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT * FROM care_circle_members
                    WHERE person_id = ? AND active = 1
                    ORDER BY role ASC, member_name COLLATE NOCASE ASC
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

    public Optional<CareCircleMember> findById(String id) {
        return db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM care_circle_members WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    public void deactivate(String id) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("UPDATE care_circle_members SET active = 0 WHERE id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
                return null;
            }
        });
    }

    private CareCircleMember map(ResultSet rs) throws SQLException {
        return new CareCircleMember(
                rs.getString("id"),
                rs.getString("person_id"),
                rs.getString("member_name"),
                Role.valueOf(rs.getString("role")),
                rs.getString("relationship_label"),
                rs.getString("contact_preference"),
                rs.getInt("active") == 1
        );
    }
}
