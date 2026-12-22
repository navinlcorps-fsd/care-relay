package com.carerelay.repository;

import com.carerelay.model.HandoffComment;
import com.carerelay.model.HandoffStatus;
import com.carerelay.model.MedicationHandoff;
import com.carerelay.model.Role;
import com.carerelay.util.DatabaseManager;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MedicationHandoffRepository {
    private final DatabaseManager db;

    public MedicationHandoffRepository(DatabaseManager db) {
        this.db = db;
    }

    public void insert(MedicationHandoff handoff) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO medication_handoffs (
                        id, person_id, medication_label, source, received_at, effective_date,
                        prior_instruction, updated_instruction, status, clarification_note,
                        acknowledged_by, acknowledged_at, shared_with_home_by, shared_with_home_at,
                        demo_data, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                ps.setString(1, handoff.id());
                ps.setString(2, handoff.personId());
                ps.setString(3, handoff.medicationLabel());
                ps.setString(4, handoff.source());
                ps.setString(5, handoff.receivedAt());
                ps.setString(6, handoff.effectiveDate());
                ps.setString(7, handoff.priorInstruction());
                ps.setString(8, handoff.updatedInstruction());
                ps.setString(9, handoff.status().name());
                ps.setString(10, handoff.clarificationNote());
                ps.setString(11, handoff.acknowledgedBy());
                ps.setString(12, handoff.acknowledgedAt());
                ps.setString(13, handoff.sharedWithHomeBy());
                ps.setString(14, handoff.sharedWithHomeAt());
                ps.setInt(15, handoff.demoData() ? 1 : 0);
                ps.setString(16, handoff.updatedAt());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void update(MedicationHandoff handoff) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    UPDATE medication_handoffs SET
                        status = ?,
                        clarification_note = ?,
                        acknowledged_by = ?,
                        acknowledged_at = ?,
                        shared_with_home_by = ?,
                        shared_with_home_at = ?,
                        updated_at = ?
                    WHERE id = ?
                    """)) {
                ps.setString(1, handoff.status().name());
                ps.setString(2, handoff.clarificationNote());
                ps.setString(3, handoff.acknowledgedBy());
                ps.setString(4, handoff.acknowledgedAt());
                ps.setString(5, handoff.sharedWithHomeBy());
                ps.setString(6, handoff.sharedWithHomeAt());
                ps.setString(7, handoff.updatedAt());
                ps.setString(8, handoff.id());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public Optional<MedicationHandoff> findById(String id) {
        return db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM medication_handoffs WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    public List<MedicationHandoff> findAll() {
        return db.inConnection(conn -> {
            List<MedicationHandoff> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM medication_handoffs ORDER BY received_at DESC");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
            return list;
        });
    }

    public List<MedicationHandoff> findByPersonId(String personId) {
        return db.inConnection(conn -> {
            List<MedicationHandoff> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM medication_handoffs WHERE person_id = ? ORDER BY received_at DESC")) {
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

    public List<MedicationHandoff> findByStatus(HandoffStatus status) {
        return db.inConnection(conn -> {
            List<MedicationHandoff> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM medication_handoffs WHERE status = ? ORDER BY received_at DESC")) {
                ps.setString(1, status.name());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(map(rs));
                    }
                }
            }
            return list;
        });
    }

    public void insertComment(HandoffComment comment) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO handoff_comments (id, handoff_id, author_name, author_role, comment_text, created_at)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """)) {
                ps.setString(1, comment.id());
                ps.setString(2, comment.handoffId());
                ps.setString(3, comment.authorName());
                ps.setString(4, comment.authorRole().name());
                ps.setString(5, comment.commentText());
                ps.setString(6, comment.createdAt());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public List<HandoffComment> findCommentsByHandoffId(String handoffId) {
        return db.inConnection(conn -> {
            List<HandoffComment> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT * FROM handoff_comments WHERE handoff_id = ? ORDER BY created_at ASC
                    """)) {
                ps.setString(1, handoffId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new HandoffComment(
                                rs.getString("id"),
                                rs.getString("handoff_id"),
                                rs.getString("author_name"),
                                Role.valueOf(rs.getString("author_role")),
                                rs.getString("comment_text"),
                                rs.getString("created_at")
                        ));
                    }
                }
            }
            return list;
        });
    }

    private MedicationHandoff map(ResultSet rs) throws SQLException {
        return new MedicationHandoff(
                rs.getString("id"),
                rs.getString("person_id"),
                rs.getString("medication_label"),
                rs.getString("source"),
                rs.getString("received_at"),
                rs.getString("effective_date"),
                rs.getString("prior_instruction"),
                rs.getString("updated_instruction"),
                HandoffStatus.valueOf(rs.getString("status")),
                rs.getString("clarification_note"),
                rs.getString("acknowledged_by"),
                rs.getString("acknowledged_at"),
                rs.getString("shared_with_home_by"),
                rs.getString("shared_with_home_at"),
                rs.getInt("demo_data") == 1,
                rs.getString("updated_at")
        );
    }
}
