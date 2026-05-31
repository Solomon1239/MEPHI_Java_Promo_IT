package com.promoit.otp.security;

import com.promoit.otp.config.AppConfig;
import com.promoit.otp.exception.ApiException;
import com.promoit.otp.model.Role;
import com.promoit.otp.model.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(AppConfig.get());

    @Test
    void generateAndParseRoundTrip() {
        User user = new User(42L, "alice", "hash", Role.ADMIN, null);

        String token = jwtService.generateToken(user);
        AuthPrincipal principal = jwtService.parse(token);

        assertEquals(42L, principal.userId());
        assertEquals("alice", principal.login());
        assertEquals(Role.ADMIN, principal.role());
        assertTrue(principal.isAdmin());
    }

    @Test
    void parseRejectsTamperedToken() {
        User user = new User(1L, "bob", "hash", Role.USER, null);
        String token = jwtService.generateToken(user);
        String tampered = token.substring(0, token.length() - 2) + "xy";

        assertThrows(ApiException.class, () -> jwtService.parse(tampered));
    }
}
