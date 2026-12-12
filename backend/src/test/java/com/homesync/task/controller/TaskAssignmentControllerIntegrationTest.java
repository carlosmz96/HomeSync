package com.homesync.task.controller;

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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.homesync.household.repository.HouseholdMembershipRepository;
import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.repository.UserRepository;
import com.homesync.shared.security.JwtService;
import com.jayway.jsonpath.JsonPath;

import lombok.RequiredArgsConstructor;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class TaskAssignmentControllerIntegrationTest {

    private final MockMvc mockMvc;
    private final UserRepository userRepository;
    private final HouseholdMembershipRepository membershipRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Test
    void assignTask_shouldReturnCreated_whenRequestIsValid() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);

        UUID householdId = createHousehold(token);
        UUID taskId = createTask(token, householdId);

        UUID membershipId = membershipRepository
                .findByHouseholdIdAndUserIdAndStatus(
                        householdId, user.getId(), "ACTIVE")
                .orElseThrow()
                .getId();

        mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks/{taskId}/assignments",
                householdId, taskId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "membershipId": "%s"
                        }
                        """.formatted(membershipId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.householdId").value(householdId.toString()))
                .andExpect(jsonPath("$.taskId").value(taskId.toString()))
                .andExpect(jsonPath("$.membershipId").value(membershipId.toString()));
    }

    @Test
    void assignTask_shouldReturnBadRequest_whenMembershipIdIsMissing() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);

        UUID householdId = createHousehold(token);
        UUID taskId = createTask(token, householdId);

        mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks/{taskId}/assignments",
                householdId, taskId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Error de validación"));
    }

    @Test
    void assignTask_shouldReturnUnauthorized_withoutToken() throws Exception {
        mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks/{taskId}/assignments",
                UUID.randomUUID(), UUID.randomUUID())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "membershipId": "%s"
                        }
                        """.formatted(UUID.randomUUID())))
                .andExpect(status().isUnauthorized());
    }

    private UUID createHousehold(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/households")
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Hogar de prueba"
                        }
                        """))
                .andExpect(status().isCreated())
                .andReturn();

        String id = JsonPath.read(
                result.getResponse().getContentAsString(), "$.id");

        return UUID.fromString(id);
    }

    private UUID createTask(String token, UUID householdId) throws Exception {
        MvcResult result = mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks", householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "title": "Limpiar la cocina",
                            "priority": "MEDIUM"
                        }
                        """))
                .andExpect(status().isCreated())
                .andReturn();

        String id = JsonPath.read(
                result.getResponse().getContentAsString(), "$.id");

        return UUID.fromString(id);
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
