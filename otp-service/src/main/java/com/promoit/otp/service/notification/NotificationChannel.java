package com.promoit.otp.service.notification;

// Один канал доставки
// (email / телефон / chatId / имя файла — смотря какой канал)
public interface NotificationChannel {

    ChannelType type();

    // Отправить код на destination. Если не вышло — бросаем NotificationException.
    void send(String destination, String code);
}
