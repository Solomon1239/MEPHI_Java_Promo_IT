package com.promoit.otp.service.notification;

import com.promoit.otp.exception.NotificationException;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.Properties;

// Отправка кода по почте через SMTP. Настройки берём из email.properties.
public class EmailNotificationService implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationService.class);

    private final String username;
    private final String password;
    private final String fromEmail;
    private final Session session;

    public EmailNotificationService() {
        Properties config = loadConfig();
        this.username = config.getProperty("email.username");
        this.password = config.getProperty("email.password");
        this.fromEmail = config.getProperty("email.from");
        this.session = Session.getInstance(config, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(username, password);
            }
        });
    }

    private Properties loadConfig() {
        try (InputStream in = EmailNotificationService.class.getClassLoader()
                .getResourceAsStream("email.properties")) {
            if (in == null) {
                throw new NotificationException("Не найден email.properties");
            }
            Properties props = new Properties();
            props.load(in);
            return props;
        } catch (Exception e) {
            throw new NotificationException("Не удалось загрузить конфигурацию email", e);
        }
    }

    @Override
    public ChannelType type() {
        return ChannelType.EMAIL;
    }

    @Override
    public void send(String toEmail, String code) {
        try {
            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(fromEmail));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail));
            message.setSubject("Your OTP Code");
            message.setText("Your verification code is: " + code);

            Transport.send(message);
            log.info("OTP-код отправлен по email на {}", toEmail);
        } catch (MessagingException e) {
            throw new NotificationException("Не удалось отправить email на " + toEmail, e);
        }
    }
}
