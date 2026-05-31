package com.promoit.otp.api;

import com.promoit.otp.api.dto.Dtos;
import com.promoit.otp.exception.ApiException;
import com.promoit.otp.model.OtpConfig;
import com.promoit.otp.service.AdminService;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;

// Админское API. Доступ только для ADMIN — это уже отсёк JwtAuthFilter.
// GET    /api/admin/config     — текущие настройки OTP
// PUT    /api/admin/config     — поменять длину кода и время жизни
// GET    /api/admin/users      — список пользователей (админов не показываем)
// DELETE /api/admin/users/{id} — удалить пользователя вместе с его кодами
public class AdminHandler extends BaseHandler {

    private final AdminService adminService;

    public AdminHandler(AdminService adminService) {
        this.adminService = adminService;
    }

    @Override
    protected void handleRequest(HttpExchange exchange) throws IOException {
        String[] s = pathSegments(exchange); // [api, admin, <resource>, {id}]
        String resource = s.length >= 3 ? s[2] : "";

        switch (resource) {
            case "config" -> handleConfig(exchange);
            case "users" -> handleUsers(exchange, s);
            default -> throw ApiException.notFound("Неизвестный эндпоинт: " + exchange.getRequestURI().getPath());
        }
    }

    private void handleConfig(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        if ("GET".equalsIgnoreCase(method)) {
            sendJson(exchange, 200, Dtos.ConfigView.of(adminService.getConfig()));
        } else if ("PUT".equalsIgnoreCase(method) || "POST".equalsIgnoreCase(method)) {
            Dtos.ConfigRequest req = readBody(exchange, Dtos.ConfigRequest.class);
            if (req.codeLength() == null || req.ttlSeconds() == null) {
                throw ApiException.badRequest("Поля codeLength и ttlSeconds обязательны");
            }
            OtpConfig updated = adminService.updateConfig(req.codeLength(), req.ttlSeconds());
            sendJson(exchange, 200, Dtos.ConfigView.of(updated));
        } else {
            throw new ApiException(405, "Метод " + method + " не поддерживается для /config");
        }
    }

    private void handleUsers(HttpExchange exchange, String[] segments) throws IOException {
        String method = exchange.getRequestMethod();

        if (segments.length == 3) {
            // /api/admin/users
            if (!"GET".equalsIgnoreCase(method)) {
                throw new ApiException(405, "Метод " + method + " не поддерживается для /users");
            }
            sendJson(exchange, 200, Dtos.UserView.of(adminService.listNonAdminUsers()));
        } else if (segments.length == 4) {
            // /api/admin/users/{id}
            if (!"DELETE".equalsIgnoreCase(method)) {
                throw new ApiException(405, "Метод " + method + " не поддерживается для /users/{id}");
            }
            long id = parseId(segments[3]);
            adminService.deleteUser(id);
            sendJson(exchange, 200, new Dtos.MessageResponse("Пользователь " + id + " удалён вместе с OTP-кодами"));
        } else {
            throw ApiException.notFound("Неизвестный эндпоинт: " + exchange.getRequestURI().getPath());
        }
    }

    private long parseId(String raw) {
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Некорректный идентификатор пользователя: " + raw);
        }
    }
}
