package com.promoit.otp.api;

import com.promoit.otp.api.dto.Dtos;
import com.promoit.otp.exception.ApiException;
import com.promoit.otp.model.Role;
import com.promoit.otp.model.User;
import com.promoit.otp.security.JwtService;
import com.promoit.otp.service.AuthService;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;

// Регистрация и вход.
// POST /api/auth/register — создать пользователя (роль USER или ADMIN)
// POST /api/auth/login    — войти, в ответ отдаём JWT
public class AuthHandler extends BaseHandler {

    private final AuthService authService;
    private final JwtService jwtService;

    public AuthHandler(AuthService authService, JwtService jwtService) {
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @Override
    protected void handleRequest(HttpExchange exchange) throws IOException {
        String[] segments = pathSegments(exchange); // [api, auth, <action>]
        String action = segments.length > 0 ? segments[segments.length - 1] : "";

        switch (action) {
            case "register" -> register(exchange);
            case "login" -> login(exchange);
            default -> throw ApiException.notFound("Неизвестный эндпоинт: " + exchange.getRequestURI().getPath());
        }
    }

    private void register(HttpExchange exchange) throws IOException {
        requireMethod(exchange, "POST");
        Dtos.RegisterRequest req = readBody(exchange, Dtos.RegisterRequest.class);
        Role role = parseRole(req.role());
        User user = authService.register(req.login(), req.password(), role);
        sendJson(exchange, 201, Dtos.UserView.of(user));
    }

    private void login(HttpExchange exchange) throws IOException {
        requireMethod(exchange, "POST");
        Dtos.LoginRequest req = readBody(exchange, Dtos.LoginRequest.class);
        String token = authService.login(req.login(), req.password());
        sendJson(exchange, 200, Dtos.TokenResponse.bearer(token, jwtService.getTtlMillis()));
    }

    private Role parseRole(String role) {
        if (role == null || role.isBlank()) {
            return Role.USER; // по умолчанию обычный пользователь
        }
        try {
            return Role.valueOf(role.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Недопустимая роль: " + role + " (ожидается USER или ADMIN)");
        }
    }
}
