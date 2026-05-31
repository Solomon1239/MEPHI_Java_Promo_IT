package com.promoit.otp.model;

// Жизненный цикл кода: создан -> либо протух, либо был использован.
public enum OtpStatus {
    ACTIVE,   // ещё можно ввести
    EXPIRED,  // вышло время жизни
    USED      // уже подтвердили, повторно нельзя
}
