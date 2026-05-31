package com.promoit.otp.service.notification;

import com.promoit.otp.config.AppConfig;
import com.promoit.otp.exception.NotificationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

// Выбирает канал по типу и шлёт код
public class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);

    private final Map<ChannelType, NotificationChannel> cache = new ConcurrentHashMap<>();
    private final Map<ChannelType, Supplier<NotificationChannel>> factories;

    public NotificationDispatcher(AppConfig config) {
        this.factories = Map.of(
                ChannelType.FILE, () -> new FileNotificationService(config),
                ChannelType.EMAIL, EmailNotificationService::new,
                ChannelType.SMS, SmsNotificationService::new,
                ChannelType.TELEGRAM, TelegramNotificationService::new);
    }

    // Отправить код по нужному каналу
    public void dispatch(ChannelType channel, String destination, String code) {
        NotificationChannel impl = cache.computeIfAbsent(channel, this::create);
        log.info("Отправка OTP-кода по каналу {} (destination={})", channel,
                destination == null ? "-" : destination);
        impl.send(destination, code);
    }

    private NotificationChannel create(ChannelType type) {
        Supplier<NotificationChannel> factory = factories.get(type);
        if (factory == null) {
            throw new NotificationException("Неизвестный канал доставки: " + type);
        }
        try {
            return factory.get();
        } catch (Exception e) {
            throw new NotificationException("Канал " + type + " недоступен/не настроен: " + e.getMessage(), e);
        }
    }
}
