package com.homesync.identity.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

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
import com.homesync.shared.security.JwtService;

import lombok.RequiredArgsConstructor;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class AuthControllerIntegrationTest {

    private final MockMvc mockMvc;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Test
    void register_shouldReturnCreated() throws Exception {
        String email = UUID.randomUUID() + "@homesync.test";

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "%s",
                            "password": "StrongPassword123!",
                            "displayName": "Carlos"
                        }
                        """.formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.displayName").value("Carlos"))
                .andExpect(jsonPath("$.status").value("PENDING_VERIFICATION"));
    }

    @Test
    void register_shouldReturnBadRequest_whenRequestIsInvalid() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "invalid-email",
                            "password": "123",
                            "displayName": ""
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Error de validación"));
    }

    @Test
    void login_shouldReturnToken_whenCredentialsAreValid() throws Exception {
        String email = UUID.randomUUID() + "@homesync.test";
        String password = "StrongPassword123!";

        createUser(email, password, UserStatus.ACTIVE);

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "%s",
                            "password": "%s"
                        }
                        """.formatted(email, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void protectedEndpoint_shouldReturnUnauthorized_withoutToken() throws Exception {
        mockMvc.perform(get("/api/v1/protected-test"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_shouldReturnUnauthorized_withInvalidToken() throws Exception {
        mockMvc.perform(get("/api/v1/protected-test")
                .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_shouldPassAuthentication_withValidToken() throws Exception {
        User user = createUser(
                UUID.randomUUID() + "@homesync.test",
                "StrongPassword123!",
                UserStatus.ACTIVE);

        String token = jwtService.generateToken(user);

        // El endpoint no existe: un 404 demuestra que se ha superado
        // el filtro de autenticación y se ha llegado al DispatcherServlet.
        mockMvc.perform(get("/api/v1/protected-test")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    private User createUser(String email, String password, UserStatus status) {
        OffsetDateTime now = OffsetDateTime.now();

        User user = new User(
                UUID.randomUUID(),
                email,
                email.toLowerCase(),
                passwordEncoder.encode(password),
                "Usuario de prueba",
                status,
                now,
                now);

        return userRepository.save(user);
    }

}
