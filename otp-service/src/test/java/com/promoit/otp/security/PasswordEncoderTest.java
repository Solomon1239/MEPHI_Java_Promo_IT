package com.promoit.otp.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordEncoderTest {

    private final PasswordEncoder encoder = new PasswordEncoder();

    @Test
    void hashDiffersFromRawAndMatches() {
        String raw = "s3cret-pass";
        String hash = encoder.hash(raw);

        assertNotEquals(raw, hash, "Хеш не должен совпадать с исходным паролем");
        assertTrue(encoder.matches(raw, hash), "Верный пароль должен проходить проверку");
    }

    @Test
    void wrongPasswordDoesNotMatch() {
        String hash = encoder.hash("correct");
        assertFalse(encoder.matches("wrong", hash));
    }

    @Test
    void nullInputsHandledGracefully() {
        assertFalse(encoder.matches(null, encoder.hash("x")));
        assertFalse(encoder.matches("x", null));
    }
}
