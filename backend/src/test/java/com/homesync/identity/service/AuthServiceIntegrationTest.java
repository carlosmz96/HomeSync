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
import com.homesync.identity.exception.AccountNotActiveException;
import com.homesync.identity.exception.InvalidCredentialsException;
import com.homesync.identity.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@SpringBootTest
@Transactional
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class AuthServiceIntegrationTest {

    private final AuthService authService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Test
    void authenticate_shouldReturnUser_whenCredentialsAreValid() {
        String email = UUID.randomUUID() + "@homesync.test";
        String password = "StrongPassword123!";

        User user = createUser(email, password, UserStatus.ACTIVE);

        User authenticatedUser = authService.authenticate(email, password);

        assertEquals(user.getId(), authenticatedUser.getId());
        assertEquals(user.getEmail(), authenticatedUser.getEmail());
    }

    @Test
    void authenticate_shouldReject_whenPasswordIsIncorrect() {
        String email = UUID.randomUUID() + "@homesync.test";

        createUser(email, "StrongPassword123!", UserStatus.ACTIVE);

        assertThrows(
                InvalidCredentialsException.class,
                () -> authService.authenticate(email, "WrongPassword123!"));
    }

    @Test
    void authenticate_shouldReject_whenUserDoesNotExist() {
        String email = UUID.randomUUID() + "@homesync.test";

        assertThrows(
                InvalidCredentialsException.class,
                () -> authService.authenticate(email, "StrongPassword123!"));
    }

    @Test
    void authenticate_shouldReject_whenAccountIsPendingVerification() {
        String email = UUID.randomUUID() + "@homesync.test";

        createUser(email, "StrongPassword123!", UserStatus.PENDING_VERIFICATION);

        assertThrows(
                AccountNotActiveException.class,
                () -> authService.authenticate(email, "StrongPassword123!"));
    }

    @Test
    void authenticate_shouldReject_whenAccountIsDisabled() {
        String email = UUID.randomUUID() + "@homesync.test";

        createUser(email, "StrongPassword123!", UserStatus.DISABLED);

        assertThrows(
                AccountNotActiveException.class,
                () -> authService.authenticate(email, "StrongPassword123!"));
    }

    private User createUser(String email, String password, UserStatus status) {
        OffsetDateTime now = OffsetDateTime.now();

        User user = new User(
                UUID.randomUUID(),
                email,
                email.trim().toLowerCase(),
                passwordEncoder.encode(password),
                "Usuario de prueba",
                status,
                now,
                now);

        return userRepository.save(user);
    }

}
