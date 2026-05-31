package com.promoit.otp.api;

import com.promoit.otp.model.Role;
import com.promoit.otp.security.JwtService;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

// Поднимаем встроенный com.sun.net.httpserver: регистрируем эндпоинты и вешаем
// JWT-фильтр на те контексты, что должны быть под защитой.
public class HttpServerBootstrap {

    private static final Logger log = LoggerFactory.getLogger(HttpServerBootstrap.class);

    private final HttpServer server;

    public HttpServerBootstrap(int port,
                               int threads,
                               JwtService jwtService,
                               AuthHandler authHandler,
                               AdminHandler adminHandler,
                               OtpHandler otpHandler) throws IOException {
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.setExecutor(Executors.newFixedThreadPool(threads));

        // Публичные эндпоинты — без авторизации.
        server.createContext("/api/auth", authHandler);
        server.createContext("/health", HttpServerBootstrap::health);

        // Только администратор.
        HttpContext adminCtx = server.createContext("/api/admin", adminHandler);
        adminCtx.getFilters().add(new JwtAuthFilter(jwtService, Role.ADMIN));

        // Любой аутентифицированный пользователь.
        HttpContext otpCtx = server.createContext("/api/otp", otpHandler);
        otpCtx.getFilters().add(new JwtAuthFilter(jwtService, null));

        log.info("HTTP-сервер сконфигурирован на порту {} ({} потоков)", port, threads);
    }

    public void start() {
        server.start();
        log.info("HTTP-сервер запущен. Доступные эндпоинты: " +
                "/api/auth/register, /api/auth/login, /api/admin/*, /api/otp/*, /health");
    }

    public void stop() {
        server.stop(0);
        log.info("HTTP-сервер остановлен");
    }

    private static void health(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
        byte[] body = "{\"status\":\"UP\"}".getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(body);
        }
        exchange.close();
    }
}
