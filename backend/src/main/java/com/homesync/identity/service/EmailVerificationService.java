package com.homesync.identity.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homesync.identity.entity.User;
import com.homesync.identity.exception.InvalidEmailVerificationTokenException;
import com.homesync.identity.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private final EmailVerificationTokenService tokenService;
    private final UserRepository userRepository;

    @Transactional
    public void verifyEmail(String rawToken) {
        UUID userId = tokenService.consumeToken(rawToken)
                .orElseThrow(InvalidEmailVerificationTokenException::new);

        User user = userRepository.findById(userId)
                .orElseThrow(InvalidEmailVerificationTokenException::new);

        boolean activated = user.activate(OffsetDateTime.now(ZoneOffset.UTC));

        if (!activated) {
            throw new InvalidEmailVerificationTokenException();
        }
    }

}
