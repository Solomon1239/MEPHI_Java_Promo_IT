package com.promoit.otp.security;

import org.mindrot.jbcrypt.BCrypt;

// Хешируем и сверяем пароли через BCrypt.
public class PasswordEncoder {

    // Стоимость хеша. 12 — нормальный компромисс между скоростью и стойкостью.
    private static final int LOG_ROUNDS = 12;

    public String hash(String rawPassword) {
        return BCrypt.hashpw(rawPassword, BCrypt.gensalt(LOG_ROUNDS));
    }

    public boolean matches(String rawPassword, String hash) {
        if (rawPassword == null || hash == null || hash.isBlank()) {
            return false;
        }
        return BCrypt.checkpw(rawPassword, hash);
    }
}
