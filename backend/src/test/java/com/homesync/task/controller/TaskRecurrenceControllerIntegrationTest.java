package com.homesync.task.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class TaskRecurrenceControllerIntegrationTest {

    private final MockMvc mockMvc;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Test
    void createRecurrence_shouldReturnCreated_whenRequestIsValid()
            throws Exception {

        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID taskId = createTask(token, householdId);

        mockMvc.perform(post(recurrenceUrl(householdId, taskId))
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(dailyRequest()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.householdId").value(householdId.toString()))
                .andExpect(jsonPath("$.taskId").value(taskId.toString()))
                .andExpect(jsonPath("$.frequency").value("DAILY"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void getRecurrence_shouldReturnExistingRule() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID taskId = createTask(token, householdId);

        createRecurrence(token, householdId, taskId);

        mockMvc.perform(get(recurrenceUrl(householdId, taskId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId").value(taskId.toString()))
                .andExpect(jsonPath("$.frequency").value("DAILY"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void updateRecurrence_shouldUpdateRuleAndReactivateIt()
            throws Exception {

        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID taskId = createTask(token, householdId);

        createRecurrence(token, householdId, taskId);

        mockMvc.perform(delete(recurrenceUrl(householdId, taskId))
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(put(recurrenceUrl(householdId, taskId))
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(weeklyRequest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.frequency").value("WEEKLY"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.daysOfWeek[0]").value(1))
                .andExpect(jsonPath("$.daysOfWeek[1]").value(3))
                .andExpect(jsonPath("$.daysOfWeek[2]").value(5));
    }

    @Test
    void deactivateRecurrence_shouldReturnNoContent()
            throws Exception {

        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID taskId = createTask(token, householdId);

        createRecurrence(token, householdId, taskId);

        mockMvc.perform(delete(recurrenceUrl(householdId, taskId))
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        // La regla se conserva, pero queda desactivada.
        mockMvc.perform(get(recurrenceUrl(householdId, taskId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void createRecurrence_shouldReturnBadRequest_whenWeeklyDaysAreMissing()
            throws Exception {

        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID taskId = createTask(token, householdId);

        mockMvc.perform(post(recurrenceUrl(householdId, taskId))
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "frequency": "WEEKLY",
                            "intervalValue": 1,
                            "startDate": "2027-01-10",
                            "startTime": "09:00:00",
                            "durationMinutes": 60,
                            "generationLeadDays": 7
                        }
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getRecurrence_shouldReturnNotFound_whenUserDoesNotBelongToHousehold()
            throws Exception {

        User owner = createUser();
        String ownerToken = jwtService.generateToken(owner);
        UUID householdId = createHousehold(ownerToken);
        UUID taskId = createTask(ownerToken, householdId);

        createRecurrence(ownerToken, householdId, taskId);

        User anotherUser = createUser();
        String anotherToken = jwtService.generateToken(anotherUser);

        mockMvc.perform(get(recurrenceUrl(householdId, taskId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + anotherToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void createRecurrence_shouldReturnUnauthorized_withoutToken()
            throws Exception {

        mockMvc.perform(post(recurrenceUrl(
                UUID.randomUUID(), UUID.randomUUID()))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(dailyRequest()))
                .andExpect(status().isUnauthorized());
    }

    private void createRecurrence(
            String token,
            UUID householdId,
            UUID taskId) throws Exception {

        mockMvc.perform(post(recurrenceUrl(householdId, taskId))
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(dailyRequest()))
                .andExpect(status().isCreated());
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

    private UUID createTask(String token, UUID householdId)
            throws Exception {

        MvcResult result = mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks", householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "title": "Tarea recurrente de prueba",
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

    private String recurrenceUrl(UUID householdId, UUID taskId) {
        return "/api/v1/households/" + householdId
                + "/tasks/" + taskId + "/recurrence";
    }

    private String dailyRequest() {
        return """
                {
                    "frequency": "DAILY",
                    "intervalValue": 1,
                    "startDate": "2027-01-10",
                    "startTime": "09:00:00",
                    "durationMinutes": 60,
                    "generationLeadDays": 7
                }
                """;
    }

    private String weeklyRequest() {
        return """
                {
                    "frequency": "WEEKLY",
                    "intervalValue": 1,
                    "startDate": "2027-01-10",
                    "startTime": "09:00:00",
                    "daysOfWeek": [1, 3, 5],
                    "durationMinutes": 60,
                    "generationLeadDays": 7
                }
                """;
    }

}
