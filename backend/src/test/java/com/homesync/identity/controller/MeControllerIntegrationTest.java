package com.homesync.identity.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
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
class MeControllerIntegrationTest {

    private final MockMvc mockMvc;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Test
    void getCurrentUser_shouldReturnUser_whenTokenIsValid() throws Exception {
        User user = createUser();

        String token = jwtService.generateToken(user);

        mockMvc.perform(get("/api/v1/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId().toString()))
                .andExpect(jsonPath("$.email").value(user.getEmail()))
                .andExpect(jsonPath("$.displayName").value(user.getDisplayName()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void getCurrentUser_shouldReturnUnauthorized_withoutToken() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getCurrentUser_shouldReturnUnauthorized_withInvalidToken() throws Exception {
        mockMvc.perform(get("/api/v1/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    private User createUser() {
        OffsetDateTime now = OffsetDateTime.now();
        String email = UUID.randomUUID() + "@homesync.test";

        User user = new User(
                UUID.randomUUID(),
                email,
                email.toLowerCase(),
                passwordEncoder.encode("StrongPassword123!"),
                "Carlos",
                UserStatus.ACTIVE,
                now,
                now);

        return userRepository.save(user);
    }

}
