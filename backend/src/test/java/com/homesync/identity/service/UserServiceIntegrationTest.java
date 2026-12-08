package com.homesync.identity.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.homesync.identity.entity.EmailVerificationToken;
import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.exception.EmailAlreadyRegisteredException;
import com.homesync.identity.repository.EmailVerificationTokenRepository;
import com.homesync.identity.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@SpringBootTest
@Transactional
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class UserServiceIntegrationTest {

    private final UserService userService;
    private final UserRepository userRepository;
    private final EmailVerificationTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;

    @Test
    void register_shouldPersistUserAndVerificationToken() {
        // Arrange
        String email = "  " + UUID.randomUUID() + "@HomeSync.test  ";
        String password = "StrongPassword123!";
        String displayName = "  Carlos  ";

        // Act
        User registeredUser = userService.register(
                email,
                password,
                displayName);

        // Assert: user
        User persistedUser = userRepository.findById(registeredUser.getId())
                .orElseThrow();

        assertEquals(email.trim(), persistedUser.getEmail());
        assertEquals(email.trim().toLowerCase(), persistedUser.getEmailNormalized());
        assertEquals("Carlos", persistedUser.getDisplayName());
        assertEquals(UserStatus.PENDING_VERIFICATION, persistedUser.getStatus());

        assertNotEquals(password, persistedUser.getPasswordHash());
        assertTrue(passwordEncoder.matches(
                password,
                persistedUser.getPasswordHash()));

        // Assert: verification token
        EmailVerificationToken token = tokenRepository.findAll()
                .stream()
                .filter(candidate -> candidate.getUserId().equals(persistedUser.getId()))
                .findFirst()
                .orElseThrow();

        assertNotNull(token.getTokenHash());
        assertEquals(64, token.getTokenHash().length());

        assertTrue(token.getExpiresAt().isAfter(OffsetDateTime.now()));
        assertTrue(token.getExpiresAt().isBefore(
                OffsetDateTime.now().plusHours(25)));
    }

    @Test
    void register_shouldRejectAlreadyRegisteredEmail() {
        // Arrange
        String email = UUID.randomUUID() + "@homesync.test";
        createUser(email);

        // Act & Assert
        assertThrows(
                EmailAlreadyRegisteredException.class,
                () -> userService.register(
                        email.toUpperCase(),
                        "StrongPassword123!",
                        "Carlos"));
    }

    private User createUser(String email) {
        OffsetDateTime now = OffsetDateTime.now();

        User user = new User(
                UUID.randomUUID(),
                email,
                email.trim().toLowerCase(),
                passwordEncoder.encode("ExistingPassword123!"),
                "Usuario existente",
                UserStatus.ACTIVE,
                now,
                now);

        return userRepository.save(user);
    }

}
