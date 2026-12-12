package com.homesync.identity.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.homesync.identity.entity.RefreshToken;
import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.repository.RefreshTokenRepository;
import com.homesync.identity.repository.UserRepository;

@SpringBootTest
@Transactional
class RefreshTokenServiceIntegrationTest {

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmailVerificationTokenGenerator tokenGenerator;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EntityManager entityManager;

    @Test
    void createToken_shouldPersistHashedToken() {
        User user = createUser(UserStatus.ACTIVE);

        String rawToken = refreshTokenService.createToken(user.getId());

        assertNotNull(rawToken);

        String tokenHash = tokenGenerator.hashToken(rawToken);

        RefreshToken savedToken = refreshTokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElseThrow();

        assertEquals(user.getId(), savedToken.getUserId());
        assertEquals(tokenHash, savedToken.getTokenHash());
        assertFalse(savedToken.isRevoked());
        assertFalse(savedToken.isExpired(OffsetDateTime.now()));
    }

    @Test
    void rotateToken_shouldCreateReplacementAndRevokePreviousToken() {
        User user = createUser(UserStatus.ACTIVE);

        String originalRawToken = refreshTokenService.createToken(user.getId());

        var result = refreshTokenService.rotateToken(originalRawToken);

        assertTrue(result.isPresent());

        String replacementRawToken = result.get().rawToken();

        assertNotEquals(originalRawToken, replacementRawToken);
        assertEquals(user.getId(), result.get().user().getId());

        entityManager.flush();
        entityManager.clear();

        RefreshToken originalToken = refreshTokenRepository
                .findByTokenHashForUpdate(
                        tokenGenerator.hashToken(originalRawToken))
                .orElseThrow();

        RefreshToken replacementToken = refreshTokenRepository
                .findByTokenHashForUpdate(
                        tokenGenerator.hashToken(replacementRawToken))
                .orElseThrow();

        assertTrue(originalToken.isRevoked());
        assertEquals(replacementToken.getId(),
                originalToken.getReplacedByTokenId());

        assertEquals(originalToken.getFamilyId(),
                replacementToken.getFamilyId());
    }

    @Test
    void rotateToken_shouldRejectUnknownToken() {
        var result = refreshTokenService.rotateToken("unknown-token");

        assertTrue(result.isEmpty());
    }

    @Test
    void rotateToken_shouldRejectExpiredToken() {
        User user = createUser(UserStatus.ACTIVE);

        OffsetDateTime createdAt = OffsetDateTime.now().minusDays(2);

        String rawToken = createStoredToken(
                user.getId(),
                UUID.randomUUID(),
                createdAt,
                createdAt.plusDays(1));

        var result = refreshTokenService.rotateToken(rawToken);

        assertTrue(result.isEmpty());
    }

    @Test
    void rotateToken_shouldRejectRevokedToken() {
        User user = createUser(UserStatus.ACTIVE);

        OffsetDateTime now = OffsetDateTime.now();

        String rawToken = createStoredToken(
                user.getId(),
                UUID.randomUUID(),
                now,
                now.plusDays(30));

        RefreshToken token = refreshTokenRepository
                .findByTokenHashForUpdate(
                        tokenGenerator.hashToken(rawToken))
                .orElseThrow();

        token.revoke(now);

        var result = refreshTokenService.rotateToken(rawToken);

        assertTrue(result.isEmpty());
    }

    @Test
    void rotateToken_shouldRevokeFamilyWhenPreviousTokenIsReused() {
        User user = createUser(UserStatus.ACTIVE);

        String originalRawToken = refreshTokenService.createToken(user.getId());

        var firstRotation = refreshTokenService
                .rotateToken(originalRawToken);

        assertTrue(firstRotation.isPresent());

        String replacementRawToken = firstRotation.get().rawToken();

        var secondRotation = refreshTokenService
                .rotateToken(originalRawToken);

        assertTrue(secondRotation.isEmpty());

        entityManager.flush();
        entityManager.clear();

        RefreshToken replacementToken = refreshTokenRepository
                .findByTokenHashForUpdate(
                        tokenGenerator.hashToken(replacementRawToken))
                .orElseThrow();

        assertTrue(replacementToken.isRevoked());
    }

    @Test
    void rotateToken_shouldRejectWhenUserIsNotActive() {
        User user = createUser(UserStatus.PENDING_VERIFICATION);

        String rawToken = refreshTokenService.createToken(user.getId());

        var result = refreshTokenService.rotateToken(rawToken);

        assertTrue(result.isEmpty());
    }

    @Test
    void revokeToken_shouldRevokeExistingToken() {
        User user = createUser(UserStatus.ACTIVE);

        String rawToken = refreshTokenService.createToken(user.getId());

        refreshTokenService.revokeToken(rawToken);

        entityManager.flush();
        entityManager.clear();

        RefreshToken token = refreshTokenRepository
                .findByTokenHashForUpdate(
                        tokenGenerator.hashToken(rawToken))
                .orElseThrow();

        assertTrue(token.isRevoked());
    }

    @Test
    void revokeToken_shouldDoNothingWhenTokenDoesNotExist() {
        assertDoesNotThrow(
                () -> refreshTokenService.revokeToken("unknown-token"));
    }

    @Test
    void revokeToken_shouldBeIdempotent() {
        User user = createUser(UserStatus.ACTIVE);

        String rawToken = refreshTokenService.createToken(user.getId());

        refreshTokenService.revokeToken(rawToken);
        assertDoesNotThrow(() -> refreshTokenService.revokeToken(rawToken));
    }

    private User createUser(UserStatus status) {
        OffsetDateTime now = OffsetDateTime.now();
        String email = UUID.randomUUID() + "@homesync.test";

        User user = new User(
                UUID.randomUUID(),
                email,
                email.toLowerCase(),
                passwordEncoder.encode("StrongPassword123!"),
                "Usuario de prueba",
                status,
                now,
                now);

        return userRepository.save(user);
    }

    private String createStoredToken(
            UUID userId,
            UUID familyId,
            OffsetDateTime createdAt,
            OffsetDateTime expiresAt) {

        String rawToken = tokenGenerator.generateRawToken();

        RefreshToken token = new RefreshToken(
                UUID.randomUUID(),
                userId,
                tokenGenerator.hashToken(rawToken),
                familyId,
                createdAt,
                expiresAt);

        refreshTokenRepository.save(token);

        return rawToken;
    }

}
