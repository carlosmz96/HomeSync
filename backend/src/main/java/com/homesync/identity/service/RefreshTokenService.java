package com.homesync.identity.service;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homesync.identity.entity.RefreshToken;
import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.repository.RefreshTokenRepository;
import com.homesync.identity.repository.UserRepository;
import com.homesync.shared.config.AuthCookieProperties;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    /* Repositories */
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;

    /* Token generator */
    private final EmailVerificationTokenGenerator tokenGenerator;

    /* Properties */
    private final AuthCookieProperties authCookieProperties;

    @Transactional
    public String createToken(UUID userId) {
        OffsetDateTime now = OffsetDateTime.now();

        String rawToken = tokenGenerator.generateRawToken();
        String tokenHash = tokenGenerator.hashToken(rawToken);

        RefreshToken refreshToken = new RefreshToken(
                UUID.randomUUID(),
                userId,
                tokenHash,
                UUID.randomUUID(),
                now,
                now.plus(authCookieProperties.refreshTokenValidity()));

        refreshTokenRepository.save(refreshToken);

        return rawToken;
    }

    @Transactional
    public Optional<RotatedRefreshToken> rotateToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }

        String tokenHash = tokenGenerator.hashToken(rawToken);

        Optional<RefreshToken> optionalToken = refreshTokenRepository.findByTokenHashForUpdate(tokenHash);

        if (optionalToken.isEmpty()) {
            return Optional.empty();
        }

        RefreshToken currentToken = optionalToken.get();
        OffsetDateTime now = OffsetDateTime.now();

        // Un token sustituido que vuelve a utilizarse indica reutilización.
        if (currentToken.getReplacedByTokenId() != null) {
            refreshTokenRepository.revokeActiveTokensByFamilyId(
                    currentToken.getFamilyId(), now);
            return Optional.empty();
        }

        if (currentToken.isRevoked() || currentToken.isExpired(now)) {
            return Optional.empty();
        }

        Optional<User> optionalUser = userRepository.findById(currentToken.getUserId());

        if (optionalUser.isEmpty()
                || optionalUser.get().getStatus() != UserStatus.ACTIVE) {
            currentToken.revoke(now);
            return Optional.empty();
        }

        String newRawToken = tokenGenerator.generateRawToken();
        String newTokenHash = tokenGenerator.hashToken(newRawToken);
        UUID newTokenId = UUID.randomUUID();

        RefreshToken replacementToken = new RefreshToken(
                newTokenId,
                currentToken.getUserId(),
                newTokenHash,
                currentToken.getFamilyId(),
                now,
                now.plus(authCookieProperties.refreshTokenValidity()));

        currentToken.markAsReplacedBy(newTokenId);
        currentToken.revoke(now);

        refreshTokenRepository.save(replacementToken);

        return Optional.of(new RotatedRefreshToken(
                optionalUser.get(),
                newRawToken));
    }

    @Transactional
    public void revokeToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }

        String tokenHash = tokenGenerator.hashToken(rawToken);

        refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
                .ifPresent(token -> token.revoke(OffsetDateTime.now()));
    }

    public record RotatedRefreshToken(
            User user,
            String rawToken) {
    }

}
