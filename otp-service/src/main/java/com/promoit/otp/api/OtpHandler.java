package com.promoit.otp.api;

import com.promoit.otp.api.dto.Dtos;
import com.promoit.otp.exception.ApiException;
import com.promoit.otp.model.OtpCode;
import com.promoit.otp.security.AuthPrincipal;
import com.promoit.otp.service.OtpService;
import com.promoit.otp.service.notification.ChannelType;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;

// Работа с кодами для обычного пользователя (нужен токен).
// POST /api/otp/generate — сгенерировать код и отправить по каналу
// POST /api/otp/validate — проверить код
public class OtpHandler extends BaseHandler {

    private final OtpService otpService;
    private final ChannelType defaultChannel;

    public OtpHandler(OtpService otpService, String defaultChannel) {
        this.otpService = otpService;
        this.defaultChannel = parseChannel(defaultChannel, ChannelType.FILE);
    }

    @Override
    protected void handleRequest(HttpExchange exchange) throws IOException {
        String[] s = pathSegments(exchange); // [api, otp, <action>]
        String action = s.length >= 3 ? s[2] : "";

        switch (action) {
            case "generate" -> generate(exchange);
            case "validate" -> validate(exchange);
            default -> throw ApiException.notFound("Неизвестный эндпоинт: " + exchange.getRequestURI().getPath());
        }
    }

    private void generate(HttpExchange exchange) throws IOException {
        requireMethod(exchange, "POST");
        AuthPrincipal principal = getPrincipal(exchange);
        Dtos.GenerateRequest req = readBody(exchange, Dtos.GenerateRequest.class);

        ChannelType channel = parseChannel(req.channel(), defaultChannel);
        OtpCode code = otpService.generateAndSend(
                principal.userId(), req.operationId(), channel, req.destination());

        sendJson(exchange, 201, Dtos.GenerateResponse.of(code));
    }

    private void validate(HttpExchange exchange) throws IOException {
        requireMethod(exchange, "POST");
        AuthPrincipal principal = getPrincipal(exchange);
        Dtos.ValidateRequest req = readBody(exchange, Dtos.ValidateRequest.class);

        otpService.validate(principal.userId(), req.operationId(), req.code());
        sendJson(exchange, 200, new Dtos.MessageResponse("Код подтверждён"));
    }

    private ChannelType parseChannel(String value, ChannelType fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return ChannelType.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest(
                    "Недопустимый канал: " + value + " (ожидается EMAIL, SMS, TELEGRAM или FILE)");
        }
    }
}
