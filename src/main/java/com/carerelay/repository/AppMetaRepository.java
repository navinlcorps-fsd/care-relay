package com.carerelay.repository;

import com.carerelay.util.DatabaseManager;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;

public class AppMetaRepository {
    private final DatabaseManager db;

    public AppMetaRepository(DatabaseManager db) {
        this.db = db;
    }

    public Optional<String> get(String key) {
        return db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT meta_value FROM app_meta WHERE meta_key = ?")) {
                ps.setString(1, key);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(rs.getString(1)) : Optional.empty();
                }
            }
        });
    }

    public void put(String key, String value) {
        db.inConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO app_meta (meta_key, meta_value) VALUES (?, ?)
                    ON CONFLICT(meta_key) DO UPDATE SET meta_value = excluded.meta_value
                    """)) {
                ps.setString(1, key);
                ps.setString(2, value);
                ps.executeUpdate();
                return null;
            }
        });
    }
}
