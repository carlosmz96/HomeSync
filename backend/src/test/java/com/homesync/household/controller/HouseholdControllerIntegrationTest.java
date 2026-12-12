package com.homesync.household.controller;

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
import org.springframework.http.HttpHeaders;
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
class HouseholdControllerIntegrationTest {

    private final MockMvc mockMvc;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Test
    void createHousehold_shouldReturnCreated_whenUserIsAuthenticated() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);

        mockMvc.perform(post("/api/v1/households")
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Mi hogar"
                        }
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.name").value("Mi hogar"))
                .andExpect(jsonPath("$.createdBy").value(user.getId().toString()));
    }

    @Test
    void createHousehold_shouldReturnBadRequest_whenNameIsBlank() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);

        mockMvc.perform(post("/api/v1/households")
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "   "
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Error de validación"));
    }

    @Test
    void createHousehold_shouldReturnUnauthorized_withoutToken() throws Exception {
        mockMvc.perform(post("/api/v1/households")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Mi hogar"
                        }
                        """))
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
                "Usuario de prueba",
                UserStatus.ACTIVE,
                now,
                now);

        return userRepository.save(user);
    }

}
