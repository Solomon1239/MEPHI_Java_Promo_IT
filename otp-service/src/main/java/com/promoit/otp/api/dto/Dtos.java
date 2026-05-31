package com.promoit.otp.api.dto;

import com.promoit.otp.model.OtpCode;
import com.promoit.otp.model.OtpConfig;
import com.promoit.otp.model.User;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

// Все DTO запросов и ответов держим тут, вложенными record'ами. Jackson с record'ами дружит.
public final class Dtos {

    private Dtos() {
    }

    // Запросы

    public record RegisterRequest(String login, String password, String role) {
    }

    public record LoginRequest(String login, String password) {
    }

    public record ConfigRequest(Integer codeLength, Integer ttlSeconds) {
    }

    public record GenerateRequest(String operationId, String channel, String destination) {
    }

    public record ValidateRequest(String operationId, String code) {
    }

    // Ответы

    public record TokenResponse(String token, String tokenType, long expiresInMs) {
        public static TokenResponse bearer(String token, long expiresInMs) {
            return new TokenResponse(token, "Bearer", expiresInMs);
        }
    }

    public record MessageResponse(String message) {
    }

    public record ErrorResponse(int status, String error) {
    }

    public record UserView(long id, String login, String role, LocalDateTime createdAt) {
        public static UserView of(User u) {
            return new UserView(u.getId(), u.getLogin(), u.getRole().name(), u.getCreatedAt());
        }

        public static List<UserView> of(List<User> users) {
            return users.stream().map(UserView::of).collect(Collectors.toList());
        }
    }

    public record ConfigView(int codeLength, int ttlSeconds, LocalDateTime updatedAt) {
        public static ConfigView of(OtpConfig c) {
            return new ConfigView(c.getCodeLength(), c.getTtlSeconds(), c.getUpdatedAt());
        }
    }

    public record GenerateResponse(long id, String operationId, String status,
            String channel, LocalDateTime expiresAt, String message) {
        public static GenerateResponse of(OtpCode c) {
            return new GenerateResponse(
                    c.getId(),
                    c.getOperationId(),
                    c.getStatus().name(),
                    c.getChannel(),
                    c.getExpiresAt(),
                    "OTP-код сгенерирован и отправлен по каналу " + c.getChannel());
        }
    }
}
