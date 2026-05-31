package com.promoit.otp.dao;

import com.promoit.otp.config.DatabaseManager;
import com.promoit.otp.model.OtpCode;
import com.promoit.otp.model.OtpStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

// Работа с таблицей otp_codes.
public class OtpCodeDao {

    private final DatabaseManager db;

    public OtpCodeDao(DatabaseManager db) {
        this.db = db;
    }

    public OtpCode create(OtpCode code) {
        String sql = "INSERT INTO otp_codes (user_id, operation_id, code, status, channel, expires_at) " +
                "VALUES (?, ?, ?, ?, ?, ?) RETURNING id, created_at";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, code.getUserId());
            ps.setString(2, code.getOperationId());
            ps.setString(3, code.getCode());
            ps.setString(4, code.getStatus().name());
            ps.setString(5, code.getChannel());
            ps.setTimestamp(6, Timestamp.valueOf(code.getExpiresAt()));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    code.setId(rs.getLong("id"));
                    code.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
                }
            }
            return code;
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка при сохранении OTP-кода", e);
        }
    }

    // Ищем активный код юзера по самому коду и, если он передан, ещё и по operationId.
    // operationId == null -> просто не добавляем это условие в WHERE.
    public Optional<OtpCode> findActive(long userId, String code, String operationId) {
        StringBuilder sql = new StringBuilder(
                "SELECT * FROM otp_codes WHERE user_id = ? AND code = ? AND status = 'ACTIVE'");
        if (operationId != null) {
            sql.append(" AND operation_id = ?");
        }
        sql.append(" ORDER BY created_at DESC LIMIT 1");

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setLong(1, userId);
            ps.setString(2, code);
            if (operationId != null) {
                ps.setString(3, operationId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка при поиске активного OTP-кода", e);
        }
    }

    public void markUsed(long id) {
        String sql = "UPDATE otp_codes SET status = 'USED', used_at = now() WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка при отметке кода как использованного", e);
        }
    }

    // Переводим все протухшие ACTIVE-коды в EXPIRED. Возвращаем, сколько строк задели.
    public int markExpired(LocalDateTime now) {
        String sql = "UPDATE otp_codes SET status = 'EXPIRED' " +
                "WHERE status = 'ACTIVE' AND expires_at <= ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(now));
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка при пометке просроченных кодов", e);
        }
    }

    // Удалить все коды пользователя напрямую (помимо каскада при удалении самого юзера).
    public int deleteByUserId(long userId) {
        String sql = "DELETE FROM otp_codes WHERE user_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка при удалении кодов пользователя", e);
        }
    }

    private OtpCode map(ResultSet rs) throws SQLException {
        OtpCode c = new OtpCode();
        c.setId(rs.getLong("id"));
        c.setUserId(rs.getLong("user_id"));
        c.setOperationId(rs.getString("operation_id"));
        c.setCode(rs.getString("code"));
        c.setStatus(OtpStatus.valueOf(rs.getString("status")));
        c.setChannel(rs.getString("channel"));
        Timestamp created = rs.getTimestamp("created_at");
        Timestamp expires = rs.getTimestamp("expires_at");
        Timestamp used = rs.getTimestamp("used_at");
        c.setCreatedAt(created == null ? null : created.toLocalDateTime());
        c.setExpiresAt(expires == null ? null : expires.toLocalDateTime());
        c.setUsedAt(used == null ? null : used.toLocalDateTime());
        return c;
    }
}
