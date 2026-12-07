package com.homesync.identity.service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EmailVerificationTokenGeneratorTest {

    private EmailVerificationTokenGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new EmailVerificationTokenGenerator();
    }

    @Test
    void shouldGenerateDifferentTokens() {
        String firstToken = generator.generateRawToken();
        String secondToken = generator.generateRawToken();

        assertNotEquals(firstToken, secondToken);
    }

    @Test
    void shouldGenerateUrlSafeToken() {
        String token = generator.generateRawToken();

        assertTrue(token.matches("^[A-Za-z0-9_-]+$"));
    }

    @Test
    void shouldGenerateSha256Hash() {
        String token = generator.generateRawToken();

        String hash = generator.hashToken(token);

        assertEquals(64, hash.length());
        assertTrue(hash.matches("^[a-f0-9]{64}$"));
    }

    @Test
    void shouldGenerateSameHashForSameToken() {
        String token = generator.generateRawToken();

        assertEquals(
                generator.hashToken(token),
                generator.hashToken(token));
    }

    @Test
    void shouldRejectEmptyToken() {
        assertThrows(
                IllegalArgumentException.class,
                () -> generator.hashToken(" "));
    }

}
