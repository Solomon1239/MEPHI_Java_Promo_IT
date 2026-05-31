package com.promoit.otp.service.notification;

import com.promoit.otp.config.AppConfig;
import com.promoit.otp.exception.NotificationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class FileNotificationService implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(FileNotificationService.class);
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path filePath;

    public FileNotificationService(AppConfig config) {
        this.filePath = Path.of(config.getString("otp.file.path", "otp-codes.txt"));
    }

    @Override
    public ChannelType type() {
        return ChannelType.FILE;
    }

    @Override
    public synchronized void send(String destination, String code) { // synchronized — пишем в один файл, без
                                                                     // перемешивания строк
        String line = String.format("[%s] destination=%s code=%s%n",
                LocalDateTime.now().format(TS),
                destination == null ? "-" : destination,
                code);
        try {
            Files.writeString(filePath, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            log.info("OTP-код сохранён в файл {}", filePath.toAbsolutePath());
        } catch (IOException e) {
            throw new NotificationException("Не удалось записать код в файл " + filePath, e);
        }
    }
}
