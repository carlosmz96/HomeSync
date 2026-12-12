package com.homesync.shared.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static com.homesync.shared.security.CsrfTestSupport.csrf;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class GlobalExceptionHandlerIntegrationTest {

    private final MockMvc mockMvc;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Test
    void register_shouldReturnConflict_whenEmailAlreadyExists() throws Exception {
        String email = createUser(UserStatus.ACTIVE);

        mockMvc.perform(post("/api/v1/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "%s",
                            "password": "StrongPassword123!",
                            "displayName": "Carlos"
                        }
                        """.formatted(email)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title")
                        .value("Correo electrónico ya registrado"))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void login_shouldReturnUnauthorized_whenCredentialsAreInvalid() throws Exception {
        String email = createUser(UserStatus.ACTIVE);

        mockMvc.perform(post("/api/v1/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "%s",
                            "password": "WrongPassword123!"
                        }
                        """.formatted(email)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title")
                        .value("Credenciales incorrectas"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void login_shouldReturnForbidden_whenAccountIsNotActive() throws Exception {
        String email = createUser(UserStatus.PENDING_VERIFICATION);

        mockMvc.perform(post("/api/v1/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "%s",
                            "password": "StrongPassword123!"
                        }
                        """.formatted(email)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title")
                        .value("Cuenta no activa"))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void verifyEmail_shouldReturnBadRequest_whenTokenIsInvalid() throws Exception {
        mockMvc.perform(post("/api/v1/auth/verify-email")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "token": "invalid-token"
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title")
                        .value("Verificación de correo no válida"))
                .andExpect(jsonPath("$.status").value(400));
    }

    private String createUser(UserStatus status) {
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

        userRepository.save(user);

        return email;
    }

}
