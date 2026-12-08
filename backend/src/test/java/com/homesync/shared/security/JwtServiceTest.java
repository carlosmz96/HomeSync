package com.homesync.shared.security;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.shared.config.JwtProperties;

class JwtServiceTest {

    private JwtService jwtService;
    private User user;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(new JwtProperties(
                encodeSecret("01234567890123456789012345678901"),
                900_000));

        OffsetDateTime now = OffsetDateTime.now();

        user = new User(
                UUID.randomUUID(),
                "carlos@homesync.test",
                "carlos@homesync.test",
                "password-hash",
                "Carlos",
                UserStatus.ACTIVE,
                now,
                now);
    }

    @Test
    void generateToken_shouldCreateValidToken() {
        String token = jwtService.generateToken(user);

        assertNotNull(token);
        assertFalse(token.isBlank());
        assertTrue(jwtService.isTokenValid(token));
    }

    @Test
    void extractUserId_shouldReturnUserIdFromToken() {
        String token = jwtService.generateToken(user);

        UUID extractedUserId = jwtService.extractUserId(token);

        assertEquals(user.getId(), extractedUserId);
    }

    @Test
    void isTokenValid_shouldReturnFalse_whenTokenHasDifferentSignature() {
        String token = jwtService.generateToken(user);

        JwtService anotherJwtService = new JwtService(new JwtProperties(
                encodeSecret("98765432109876543210987654321098"),
                900_000));

        assertFalse(anotherJwtService.isTokenValid(token));
    }

    @Test
    void isTokenValid_shouldReturnFalse_whenTokenIsMalformed() {
        assertFalse(jwtService.isTokenValid("this-is-not-a-jwt"));
    }

    private String encodeSecret(String secret) {
        return Base64.getEncoder().encodeToString(
                secret.getBytes(StandardCharsets.UTF_8));
    }

}
