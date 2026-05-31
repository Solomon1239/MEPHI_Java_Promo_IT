package com.promoit.otp.dao;

import com.promoit.otp.config.DatabaseManager;
import com.promoit.otp.model.OtpConfig;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

// Работа с otp_config. Запись там всегда одна, с id = 1 — это держит CHECK в схеме.
public class OtpConfigDao {

    private final DatabaseManager db;

    public OtpConfigDao(DatabaseManager db) {
        this.db = db;
    }

    public Optional<OtpConfig> find() {
        String sql = "SELECT id, code_length, ttl_seconds, updated_at FROM otp_config WHERE id = 1";
        try (Connection conn = db.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            if (rs.next()) {
                OtpConfig cfg = new OtpConfig();
                cfg.setId(rs.getInt("id"));
                cfg.setCodeLength(rs.getInt("code_length"));
                cfg.setTtlSeconds(rs.getInt("ttl_seconds"));
                cfg.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
                return Optional.of(cfg);
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка при чтении конфигурации OTP", e);
        }
    }

    // UPSERT: одним запросом и вставляем, и обновляем единственную строку.
    // Так гарантированно не появится второй записи.
    public OtpConfig save(int codeLength, int ttlSeconds) {
        String sql = "INSERT INTO otp_config (id, code_length, ttl_seconds, updated_at) " +
                "VALUES (1, ?, ?, now()) " +
                "ON CONFLICT (id) DO UPDATE SET code_length = EXCLUDED.code_length, " +
                "ttl_seconds = EXCLUDED.ttl_seconds, updated_at = now() " +
                "RETURNING id, code_length, ttl_seconds, updated_at";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, codeLength);
            ps.setInt(2, ttlSeconds);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                OtpConfig cfg = new OtpConfig();
                cfg.setId(rs.getInt("id"));
                cfg.setCodeLength(rs.getInt("code_length"));
                cfg.setTtlSeconds(rs.getInt("ttl_seconds"));
                cfg.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
                return cfg;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка при сохранении конфигурации OTP", e);
        }
    }
}
