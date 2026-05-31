package com.promoit.otp.security;

import com.promoit.otp.config.AppConfig;
import com.promoit.otp.exception.ApiException;
import com.promoit.otp.model.Role;
import com.promoit.otp.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

// Выпускаем и проверяем JWT. Внутри токена subject = login, плюс claim'ы userId и role.
// Подписываем симметричным секретом (HMAC-SHA), время жизни берём из конфига.
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private final SecretKey key;
    private final long ttlMillis;
    private final String issuer;

    public JwtService(AppConfig config) {
        String secret = config.getString("jwt.secret");
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("jwt.secret должен быть не короче 32 байт для HS256");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.ttlMillis = config.getInt("jwt.ttl.minutes", 60) * 60_000L;
        this.issuer = config.getString("jwt.issuer", "otp-service");
    }

    public String generateToken(User user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + ttlMillis);
        return Jwts.builder()
                .issuer(issuer)
                .subject(user.getLogin())
                .claim("userId", user.getId())
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(key)
                .compact();
    }

    // Проверяем подпись и срок, достаём из токена данные пользователя.
    public AuthPrincipal parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(issuer)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            long userId = claims.get("userId", Number.class).longValue();
            Role role = Role.valueOf(claims.get("role", String.class));
            return new AuthPrincipal(userId, claims.getSubject(), role);
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Невалидный JWT: {}", e.getMessage());
            throw ApiException.unauthorized("Невалидный или просроченный токен");
        }
    }

    public long getTtlMillis() {
        return ttlMillis;
    }
}
