package com.promoit.otp.exception;

// Не получилось доставить код по выбранному каналу.
public class NotificationException extends RuntimeException {

    public NotificationException(String message, Throwable cause) {
        super(message, cause);
    }

    public NotificationException(String message) {
        super(message);
    }
}
