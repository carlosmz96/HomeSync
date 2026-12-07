package com.homesync.identity.service;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homesync.identity.entity.EmailVerificationToken;
import com.homesync.identity.repository.EmailVerificationTokenRepository;

@Service
public class EmailVerificationTokenService {

    private static final long TOKEN_VALIDITY_HOURS = 24;

    private final EmailVerificationTokenRepository tokenRepository;
    private final EmailVerificationTokenGenerator tokenGenerator;

    public EmailVerificationTokenService(
            EmailVerificationTokenRepository tokenRepository,
            EmailVerificationTokenGenerator tokenGenerator) {
        this.tokenRepository = tokenRepository;
        this.tokenGenerator = tokenGenerator;
    }

    @Transactional
    public String createToken(UUID userId) {
        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime expiresAt = now.plusHours(TOKEN_VALIDITY_HOURS);

        String rawToken = tokenGenerator.generateRawToken();
        String tokenHash = tokenGenerator.hashToken(rawToken);

        EmailVerificationToken token = new EmailVerificationToken(
                UUID.randomUUID(),
                userId,
                tokenHash,
                now,
                expiresAt);

        tokenRepository.save(token);

        return rawToken;
    }

    @Transactional
    public Optional<UUID> consumeToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }

        String tokenHash = tokenGenerator.hashToken(rawToken);

        Optional<UUID> userId = tokenRepository.findUserIdByTokenHash(tokenHash);

        if (userId.isEmpty()) {
            return Optional.empty();
        }

        OffsetDateTime now = OffsetDateTime.now();

        int updatedRows = tokenRepository.consumeIfValid(tokenHash, now);

        if (updatedRows != 1) {
            return Optional.empty();
        }

        return userId;
    }

}
