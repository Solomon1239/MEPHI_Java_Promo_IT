package com.promoit.otp.api;

import com.promoit.otp.api.dto.Dtos;
import com.promoit.otp.exception.ApiException;
import com.promoit.otp.exception.NotificationException;
import com.promoit.otp.security.AuthPrincipal;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

// Общий предок для обработчиков: логирует запрос и ответ, ловит ошибки в одном
// месте и даёт мелкие утилиты — прочитать тело, отдать JSON.
public abstract class BaseHandler implements HttpHandler {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    public static final String PRINCIPAL_ATTR = "principal";

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        long start = System.currentTimeMillis();
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        AuthPrincipal principal = getPrincipalOrNull(exchange);
        String who = principal == null ? "anonymous" : principal.login() + "/" + principal.role();

        log.info("--> {} {} (пользователь: {}, от: {})", method, path, who,
                exchange.getRemoteAddress());

        try {
            handleRequest(exchange);
        } catch (ApiException e) {
            log.warn("Запрос {} {} отклонён: {} ({})", method, path, e.getMessage(), e.getStatusCode());
            sendError(exchange, e.getStatusCode(), e.getMessage());
        } catch (NotificationException e) {
            log.error("Ошибка доставки кода для {} {}: {}", method, path, e.getMessage());
            sendError(exchange, 502, "Не удалось доставить код: " + e.getMessage());
        } catch (Exception e) {
            log.error("Необработанная ошибка при {} {}: {}", method, path, e.getMessage(), e);
            sendError(exchange, 500, "Внутренняя ошибка сервера");
        } finally {
            long took = System.currentTimeMillis() - start;
            log.info("<-- {} {} обработан за {} мс", method, path, took);
            exchange.close();
        }
    }

    protected abstract void handleRequest(HttpExchange exchange) throws IOException;

    // утилиты

    protected void requireMethod(HttpExchange exchange, String expected) {
        if (!expected.equalsIgnoreCase(exchange.getRequestMethod())) {
            throw new ApiException(405, "Метод " + exchange.getRequestMethod() + " не поддерживается");
        }
    }

    protected AuthPrincipal getPrincipal(HttpExchange exchange) {
        AuthPrincipal p = getPrincipalOrNull(exchange);
        if (p == null) {
            throw ApiException.unauthorized("Требуется аутентификация");
        }
        return p;
    }

    protected AuthPrincipal getPrincipalOrNull(HttpExchange exchange) {
        Object attr = exchange.getAttribute(PRINCIPAL_ATTR);
        return attr instanceof AuthPrincipal ? (AuthPrincipal) attr : null;
    }

    protected <T> T readBody(HttpExchange exchange, Class<T> type) throws IOException {
        try (InputStream in = exchange.getRequestBody()) {
            byte[] bytes = in.readAllBytes();
            if (bytes.length == 0) {
                throw ApiException.badRequest("Тело запроса пустое");
            }
            try {
                return JsonMapper.INSTANCE.readValue(bytes, type);
            } catch (Exception e) {
                throw ApiException.badRequest("Некорректный JSON в теле запроса");
            }
        }
    }

    protected Map<String, String> queryParams(HttpExchange exchange) {
        Map<String, String> params = new HashMap<>();
        String query = exchange.getRequestURI().getRawQuery();
        if (query == null || query.isBlank()) {
            return params;
        }
        for (String pair : query.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                params.put(
                        java.net.URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8),
                        java.net.URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8));
            }
        }
        return params;
    }

    // Режем путь на сегменты, пустые отбрасываем: "/api/admin/users/5" -> [api,
    // admin, users, 5]
    protected String[] pathSegments(HttpExchange exchange) {
        String path = exchange.getRequestURI().getPath();
        return java.util.Arrays.stream(path.split("/"))
                .filter(s -> !s.isBlank())
                .toArray(String[]::new);
    }

    protected void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] payload = JsonMapper.INSTANCE.writeValueAsBytes(body);
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, payload.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(payload);
        }
        log.debug("Ответ {} {} -> {}", exchange.getRequestMethod(),
                exchange.getRequestURI().getPath(), status);
    }

    protected void sendError(HttpExchange exchange, int status, String message) throws IOException {
        sendJson(exchange, status, new Dtos.ErrorResponse(status, message));
    }
}
