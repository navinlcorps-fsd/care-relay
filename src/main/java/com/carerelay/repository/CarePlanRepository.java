package com.carerelay.repository;

import com.carerelay.model.CarePlanAcknowledgement;
import com.carerelay.model.CarePlanVersion;
import com.carerelay.model.Role;
import com.carerelay.util.DatabaseManager;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CarePlanRepository {
    private final DatabaseManager db;

    public CarePlanRepository(DatabaseManager db) {
        this.db = db;
    }

    public int nextVersionNumber(String personId) {
        return db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT COALESCE(MAX(version_number), 0) + 1 FROM care_plan_versions WHERE person_id = ?")) {
                ps.setString(1, personId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 1;
                }
            }
        });
    }

    public void insertVersion(CarePlanVersion version) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO care_plan_versions (
                        id, person_id, version_number, title, source, author_name, author_role,
                        daily_support_section, appointments_section, contacts_section,
                        additional_notes, change_summary, demo_data, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                ps.setString(1, version.id());
                ps.setString(2, version.personId());
                ps.setInt(3, version.versionNumber());
                ps.setString(4, version.title());
                ps.setString(5, version.source());
                ps.setString(6, version.authorName());
                ps.setString(7, version.authorRole().name());
                ps.setString(8, version.dailySupportSection());
                ps.setString(9, version.appointmentsSection());
                ps.setString(10, version.contactsSection());
                ps.setString(11, version.additionalNotes());
                ps.setString(12, version.changeSummary());
                ps.setInt(13, version.demoData() ? 1 : 0);
                ps.setString(14, version.createdAt());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public List<CarePlanVersion> findVersionsByPersonId(String personId) {
        return db.inConnection(conn -> {
            List<CarePlanVersion> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT * FROM care_plan_versions
                    WHERE person_id = ?
                    ORDER BY version_number DESC
                    """)) {
                ps.setString(1, personId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapVersion(rs));
                    }
                }
            }
            return list;
        });
    }

    public Optional<CarePlanVersion> findLatestVersion(String personId) {
        return db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT * FROM care_plan_versions
                    WHERE person_id = ?
                    ORDER BY version_number DESC
                    LIMIT 1
                    """)) {
                ps.setString(1, personId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapVersion(rs)) : Optional.empty();
                }
            }
        });
    }

    public Optional<CarePlanVersion> findVersionById(String id) {
        return db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM care_plan_versions WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapVersion(rs)) : Optional.empty();
                }
            }
        });
    }

    public void insertAcknowledgement(CarePlanAcknowledgement ack) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO care_plan_acknowledgements (
                        id, plan_version_id, person_id, member_id, member_name,
                        member_role, acknowledged, note, acknowledged_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                ps.setString(1, ack.id());
                ps.setString(2, ack.planVersionId());
                ps.setString(3, ack.personId());
                ps.setString(4, ack.memberId());
                ps.setString(5, ack.memberName());
                ps.setString(6, ack.memberRole().name());
                ps.setInt(7, ack.acknowledged() ? 1 : 0);
                ps.setString(8, ack.note());
                ps.setString(9, ack.acknowledgedAt());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void updateAcknowledgement(CarePlanAcknowledgement ack) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    UPDATE care_plan_acknowledgements SET
                        acknowledged = ?,
                        note = ?,
                        acknowledged_at = ?
                    WHERE id = ?
                    """)) {
                ps.setInt(1, ack.acknowledged() ? 1 : 0);
                ps.setString(2, ack.note());
                ps.setString(3, ack.acknowledgedAt());
                ps.setString(4, ack.id());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public List<CarePlanAcknowledgement> findAcknowledgementsByVersionId(String versionId) {
        return db.inConnection(conn -> {
            List<CarePlanAcknowledgement> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT * FROM care_plan_acknowledgements
                    WHERE plan_version_id = ?
                    ORDER BY member_role ASC, member_name COLLATE NOCASE ASC
                    """)) {
                ps.setString(1, versionId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapAck(rs));
                    }
                }
            }
            return list;
        });
    }

    public List<CarePlanAcknowledgement> findPendingAcknowledgementsForLatestPlans() {
        return db.inConnection(conn -> {
            List<CarePlanAcknowledgement> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT a.* FROM care_plan_acknowledgements a
                    JOIN care_plan_versions v ON v.id = a.plan_version_id
                    WHERE a.acknowledged = 0
                      AND v.version_number = (
                          SELECT MAX(v2.version_number) FROM care_plan_versions v2 WHERE v2.person_id = v.person_id
                      )
                    ORDER BY v.created_at DESC, a.member_name COLLATE NOCASE ASC
                    """);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapAck(rs));
                }
            }
            return list;
        });
    }

    public Optional<CarePlanAcknowledgement> findAcknowledgementByVersionAndMember(String versionId, String memberId) {
        return db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT * FROM care_plan_acknowledgements
                    WHERE plan_version_id = ? AND member_id = ?
                    """)) {
                ps.setString(1, versionId);
                ps.setString(2, memberId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapAck(rs)) : Optional.empty();
                }
            }
        });
    }

    private CarePlanVersion mapVersion(ResultSet rs) throws SQLException {
        return new CarePlanVersion(
                rs.getString("id"),
                rs.getString("person_id"),
                rs.getInt("version_number"),
                rs.getString("title"),
                rs.getString("source"),
                rs.getString("author_name"),
                Role.valueOf(rs.getString("author_role")),
                rs.getString("daily_support_section"),
                rs.getString("appointments_section"),
                rs.getString("contacts_section"),
                rs.getString("additional_notes"),
                rs.getString("change_summary"),
                rs.getInt("demo_data") == 1,
                rs.getString("created_at")
        );
    }

    private CarePlanAcknowledgement mapAck(ResultSet rs) throws SQLException {
        return new CarePlanAcknowledgement(
                rs.getString("id"),
                rs.getString("plan_version_id"),
                rs.getString("person_id"),
                rs.getString("member_id"),
                rs.getString("member_name"),
                Role.valueOf(rs.getString("member_role")),
                rs.getInt("acknowledged") == 1,
                rs.getString("note"),
                rs.getString("acknowledged_at")
        );
    }
}
