package com.carerelay.repository;

import com.carerelay.model.Person;
import com.carerelay.util.DatabaseManager;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PersonRepository {
    private final DatabaseManager db;

    public PersonRepository(DatabaseManager db) {
        this.db = db;
    }

    public void insert(Person person) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO people (
                        id, full_name, relationship_tag, preferred_contact_method,
                        preferred_language, home_contact_window, accessibility_note,
                        primary_clinic_ref, next_appointment_label, demo_data,
                        created_at, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                ps.setString(1, person.id());
                ps.setString(2, person.fullName());
                ps.setString(3, person.relationshipTag());
                ps.setString(4, person.preferredContactMethod());
                ps.setString(5, person.preferredLanguage());
                ps.setString(6, person.homeContactWindow());
                ps.setString(7, person.accessibilityNote());
                ps.setString(8, person.primaryClinicRef());
                ps.setString(9, person.nextAppointmentLabel());
                ps.setInt(10, person.demoData() ? 1 : 0);
                ps.setString(11, person.createdAt());
                ps.setString(12, person.updatedAt());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void update(Person person) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    UPDATE people SET
                        full_name = ?,
                        relationship_tag = ?,
                        preferred_contact_method = ?,
                        preferred_language = ?,
                        home_contact_window = ?,
                        accessibility_note = ?,
                        primary_clinic_ref = ?,
                        next_appointment_label = ?,
                        updated_at = ?
                    WHERE id = ?
                    """)) {
                ps.setString(1, person.fullName());
                ps.setString(2, person.relationshipTag());
                ps.setString(3, person.preferredContactMethod());
                ps.setString(4, person.preferredLanguage());
                ps.setString(5, person.homeContactWindow());
                ps.setString(6, person.accessibilityNote());
                ps.setString(7, person.primaryClinicRef());
                ps.setString(8, person.nextAppointmentLabel());
                ps.setString(9, person.updatedAt());
                ps.setString(10, person.id());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public Optional<Person> findById(String id) {
        return db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM people WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    public List<Person> findAll() {
        return db.inConnection(conn -> {
            List<Person> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM people ORDER BY full_name COLLATE NOCASE ASC");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
            return list;
        });
    }

    public List<Person> search(String query) {
        if (query == null || query.isBlank()) {
            return findAll();
        }
        String pattern = "%" + escapeLike(query.trim()) + "%";
        return db.inConnection(conn -> {
            List<Person> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT * FROM people "
                            + "WHERE full_name LIKE ? ESCAPE '\\' COLLATE NOCASE "
                            + "   OR relationship_tag LIKE ? ESCAPE '\\' COLLATE NOCASE "
                            + "   OR primary_clinic_ref LIKE ? ESCAPE '\\' COLLATE NOCASE "
                            + "ORDER BY full_name COLLATE NOCASE ASC")) {
                ps.setString(1, pattern);
                ps.setString(2, pattern);
                ps.setString(3, pattern);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(map(rs));
                    }
                }
            }
            return list;
        });
    }

    public int count() {
        return db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM people");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        });
    }

    private static String escapeLike(String input) {
        return input.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private Person map(ResultSet rs) throws SQLException {
        return new Person(
                rs.getString("id"),
                rs.getString("full_name"),
                rs.getString("relationship_tag"),
                rs.getString("preferred_contact_method"),
                rs.getString("preferred_language"),
                rs.getString("home_contact_window"),
                rs.getString("accessibility_note"),
                rs.getString("primary_clinic_ref"),
                rs.getString("next_appointment_label"),
                rs.getInt("demo_data") == 1,
                rs.getString("created_at"),
                rs.getString("updated_at")
        );
    }
}
