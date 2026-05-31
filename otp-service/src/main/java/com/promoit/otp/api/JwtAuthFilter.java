package com.promoit.otp.api;

import com.promoit.otp.api.dto.Dtos;
import com.promoit.otp.exception.ApiException;
import com.promoit.otp.model.Role;
import com.promoit.otp.security.AuthPrincipal;
import com.promoit.otp.security.JwtService;
import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpExchange;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;

// Проверка JWT перед обработчиком. Достаём токен из "Authorization: Bearer ...",
// валидируем и кладём AuthPrincipal в атрибут запроса. Если для контекста задана
// роль — сверяем её. Не прошёл — отвечаем 401/403 и дальше по цепочке не пускаем.
public class JwtAuthFilter extends Filter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);

    private final JwtService jwtService;
    private final Role requiredRole; // null => достаточно любой аутентификации

    public JwtAuthFilter(JwtService jwtService, Role requiredRole) {
        this.jwtService = jwtService;
        this.requiredRole = requiredRole;
    }

    @Override
    public void doFilter(HttpExchange exchange, Chain chain) throws IOException {
        try {
            String header = exchange.getRequestHeaders().getFirst("Authorization");
            if (header == null || !header.startsWith("Bearer ")) {
                throw ApiException.unauthorized("Отсутствует заголовок Authorization: Bearer <token>");
            }
            String token = header.substring("Bearer ".length()).trim();
            AuthPrincipal principal = jwtService.parse(token);

            if (requiredRole != null && principal.role() != requiredRole) {
                throw ApiException.forbidden("Недостаточно прав: требуется роль " + requiredRole);
            }

            exchange.setAttribute(BaseHandler.PRINCIPAL_ATTR, principal);
            chain.doFilter(exchange);
        } catch (ApiException e) {
            log.warn("Доступ к {} отклонён: {}", exchange.getRequestURI().getPath(), e.getMessage());
            reject(exchange, e.getStatusCode(), e.getMessage());
        }
    }

    private void reject(HttpExchange exchange, int status, String message) throws IOException {
        byte[] payload = JsonMapper.INSTANCE.writeValueAsBytes(new Dtos.ErrorResponse(status, message));
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, payload.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(payload);
        }
        exchange.close();
    }

    @Override
    public String description() {
        return "JWT auth filter" + (requiredRole == null ? "" : " (role=" + requiredRole + ")");
    }
}
