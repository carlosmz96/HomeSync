package com.homesync.identity.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.exception.InvalidEmailVerificationTokenException;
import com.homesync.identity.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@SpringBootTest
@Transactional
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class EmailVerificationServiceIntegrationTest {

    private final EmailVerificationService emailVerificationService;
    private final EmailVerificationTokenService tokenService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Test
    void verifyEmail_shouldActivateUser_whenTokenIsValid() {
        User user = createPendingUser();

        String rawToken = tokenService.createToken(user.getId());

        emailVerificationService.verifyEmail(rawToken);

        User verifiedUser = userRepository.findById(user.getId())
                .orElseThrow();

        assertEquals(UserStatus.ACTIVE, verifiedUser.getStatus());
    }

    @Test
    void verifyEmail_shouldReject_whenTokenIsInvalid() {
        assertThrows(
                InvalidEmailVerificationTokenException.class,
                () -> emailVerificationService.verifyEmail("invalid-token"));
    }

    @Test
    void verifyEmail_shouldReject_whenTokenWasAlreadyUsed() {
        User user = createPendingUser();

        String rawToken = tokenService.createToken(user.getId());

        emailVerificationService.verifyEmail(rawToken);

        assertThrows(
                InvalidEmailVerificationTokenException.class,
                () -> emailVerificationService.verifyEmail(rawToken));
    }

    private User createPendingUser() {
        OffsetDateTime now = OffsetDateTime.now();
        String email = UUID.randomUUID() + "@homesync.test";

        User user = new User(
                UUID.randomUUID(),
                email,
                email.toLowerCase(),
                passwordEncoder.encode("StrongPassword123!"),
                "Usuario de prueba",
                UserStatus.PENDING_VERIFICATION,
                now,
                now);

        return userRepository.save(user);
    }

}
