package com.carerelay.repository;

import com.carerelay.model.FollowUpOutreach;
import com.carerelay.model.FollowUpStatus;
import com.carerelay.model.FollowUpTask;
import com.carerelay.model.Role;
import com.carerelay.util.DatabaseManager;
import com.carerelay.util.DateTimeUtil;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FollowUpRepository {
    private final DatabaseManager db;

    public FollowUpRepository(DatabaseManager db) {
        this.db = db;
    }

    public void insert(FollowUpTask task) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO follow_ups (
                        id, person_id, title, clinic_source, request_description,
                        owner_name, owner_role, due_date, contact_method, status,
                        confirmation_details, latest_outreach_note, demo_data, created_at, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                ps.setString(1, task.id());
                ps.setString(2, task.personId());
                ps.setString(3, task.title());
                ps.setString(4, task.clinicSource());
                ps.setString(5, task.requestDescription());
                ps.setString(6, task.ownerName());
                ps.setString(7, task.ownerRole().name());
                ps.setString(8, task.dueDate().toString());
                ps.setString(9, task.contactMethod());
                ps.setString(10, task.status().name());
                ps.setString(11, task.confirmationDetails());
                ps.setString(12, task.latestOutreachNote());
                ps.setInt(13, task.demoData() ? 1 : 0);
                ps.setString(14, task.createdAt());
                ps.setString(15, task.updatedAt());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void update(FollowUpTask task) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    UPDATE follow_ups SET
                        owner_name = ?,
                        owner_role = ?,
                        due_date = ?,
                        contact_method = ?,
                        status = ?,
                        confirmation_details = ?,
                        latest_outreach_note = ?,
                        updated_at = ?
                    WHERE id = ?
                    """)) {
                ps.setString(1, task.ownerName());
                ps.setString(2, task.ownerRole().name());
                ps.setString(3, task.dueDate().toString());
                ps.setString(4, task.contactMethod());
                ps.setString(5, task.status().name());
                ps.setString(6, task.confirmationDetails());
                ps.setString(7, task.latestOutreachNote());
                ps.setString(8, task.updatedAt());
                ps.setString(9, task.id());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public Optional<FollowUpTask> findById(String id) {
        return db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM follow_ups WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    public List<FollowUpTask> findAll() {
        return db.inConnection(conn -> {
            List<FollowUpTask> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM follow_ups ORDER BY due_date ASC, updated_at DESC");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
            return list;
        });
    }

    public List<FollowUpTask> findByPersonId(String personId) {
        return db.inConnection(conn -> {
            List<FollowUpTask> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM follow_ups WHERE person_id = ? ORDER BY due_date ASC")) {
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

    public void insertOutreach(FollowUpOutreach outreach) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO follow_up_outreach (
                        id, follow_up_id, actor_name, actor_role, channel, summary, response_note, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                ps.setString(1, outreach.id());
                ps.setString(2, outreach.followUpId());
                ps.setString(3, outreach.actorName());
                ps.setString(4, outreach.actorRole().name());
                ps.setString(5, outreach.channel());
                ps.setString(6, outreach.summary());
                ps.setString(7, outreach.responseNote());
                ps.setString(8, outreach.createdAt());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public List<FollowUpOutreach> findOutreachByFollowUpId(String followUpId) {
        return db.inConnection(conn -> {
            List<FollowUpOutreach> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT * FROM follow_up_outreach WHERE follow_up_id = ? ORDER BY created_at ASC
                    """)) {
                ps.setString(1, followUpId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new FollowUpOutreach(
                                rs.getString("id"),
                                rs.getString("follow_up_id"),
                                rs.getString("actor_name"),
                                Role.valueOf(rs.getString("actor_role")),
                                rs.getString("channel"),
                                rs.getString("summary"),
                                rs.getString("response_note"),
                                rs.getString("created_at")
                        ));
                    }
                }
            }
            return list;
        });
    }

    private FollowUpTask map(ResultSet rs) throws SQLException {
        return new FollowUpTask(
                rs.getString("id"),
                rs.getString("person_id"),
                rs.getString("title"),
                rs.getString("clinic_source"),
                rs.getString("request_description"),
                rs.getString("owner_name"),
                Role.valueOf(rs.getString("owner_role")),
                DateTimeUtil.parseDate(rs.getString("due_date")),
                rs.getString("contact_method"),
                FollowUpStatus.valueOf(rs.getString("status")),
                rs.getString("confirmation_details"),
                rs.getString("latest_outreach_note"),
                rs.getInt("demo_data") == 1,
                rs.getString("created_at"),
                rs.getString("updated_at")
        );
    }
}
