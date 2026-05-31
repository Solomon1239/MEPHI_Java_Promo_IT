package com.promoit.otp.service.notification;

import com.promoit.otp.exception.NotificationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

// Отправка кода через Telegram Bot API на обычном java.net.http.HttpClient.
// Настройки в telegram.properties. destination — это chatId; если он пуст, берём
// telegram.default.chat.id из конфига.
public class TelegramNotificationService implements NotificationChannel {

    private static final Logger logger = LoggerFactory.getLogger(TelegramNotificationService.class);

    private final String telegramApiUrl;
    private final String botToken;
    private final String defaultChatId;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public TelegramNotificationService() {
        Properties config = loadConfig();
        this.telegramApiUrl = config.getProperty("telegram.api.url", "https://api.telegram.org/bot");
        this.botToken = config.getProperty("telegram.bot.token");
        this.defaultChatId = config.getProperty("telegram.default.chat.id", "");
    }

    private Properties loadConfig() {
        try (InputStream in = TelegramNotificationService.class.getClassLoader()
                .getResourceAsStream("telegram.properties")) {
            if (in == null) {
                throw new NotificationException("Не найден telegram.properties");
            }
            Properties props = new Properties();
            props.load(in);
            return props;
        } catch (Exception e) {
            throw new NotificationException("Не удалось загрузить конфигурацию Telegram", e);
        }
    }

    @Override
    public ChannelType type() {
        return ChannelType.TELEGRAM;
    }

    @Override
    public void send(String destination, String code) {
        String chatId = (destination == null || destination.isBlank()) ? defaultChatId : destination;
        if (chatId == null || chatId.isBlank()) {
            throw new NotificationException("Не задан chatId для отправки в Telegram");
        }

        String message = String.format("Your confirmation code is: %s", code);
        String url = String.format("%s%s/sendMessage?chat_id=%s&text=%s",
                telegramApiUrl,
                botToken,
                urlEncode(chatId),
                urlEncode(message));

        sendTelegramRequest(url, chatId);
    }

    private void sendTelegramRequest(String url, String chatId) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int statusCode = response.statusCode();
            if (statusCode != 200) {
                throw new NotificationException("Telegram API вернул статус " + statusCode + ": " + response.body());
            }
            logger.info("OTP-код отправлен в Telegram (chatId={})", chatId);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new NotificationException("Отправка в Telegram прервана", e);
        } catch (IOException e) {
            throw new NotificationException("Ошибка ввода-вывода при отправке в Telegram", e);
        }
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
