package com.homesync.task.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.repository.UserRepository;
import com.homesync.shared.security.JwtService;
import com.homesync.task.entity.TaskOccurrence;
import com.homesync.task.entity.TaskOccurrenceStatus;
import com.homesync.task.repository.TaskOccurrenceRepository;
import com.jayway.jsonpath.JsonPath;

import lombok.RequiredArgsConstructor;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class TaskOccurrenceControllerIntegrationTest {

    private final MockMvc mockMvc;
    private final UserRepository userRepository;
    private final TaskOccurrenceRepository occurrenceRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Test
    void getOccurrences_shouldReturnPaginatedResultsInAscendingOrder() throws Exception {
        Fixture fixture = createFixture();

        OffsetDateTime first = OffsetDateTime.now().plusDays(1).withNano(0);
        OffsetDateTime second = first.plusDays(1);
        OffsetDateTime third = first.plusDays(2);

        // Insertamos en orden inverso para comprobar la ordenación.
        createOccurrence(fixture, third);
        createOccurrence(fixture, first);
        createOccurrence(fixture, second);

        mockMvc.perform(get(occurrencesUrl(fixture))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].startsAt").value(first.toString()))
                .andExpect(jsonPath("$.content[1].startsAt").value(second.toString()))
                .andExpect(jsonPath("$.content[2].startsAt").value(third.toString()))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void getOccurrences_shouldFilterByStatus() throws Exception {
        Fixture fixture = createFixture();

        OffsetDateTime first = OffsetDateTime.now().plusDays(1).withNano(0);
        OffsetDateTime second = first.plusDays(1);

        createOccurrence(fixture, first);

        TaskOccurrence completed = createOccurrence(fixture, second);
        completed.changeStatus(TaskOccurrenceStatus.COMPLETED);
        occurrenceRepository.save(completed);

        mockMvc.perform(get(occurrencesUrl(fixture))
                .param("status", "COMPLETED")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].status").value("COMPLETED"));
    }

    @Test
    void getOccurrences_shouldFilterByDateRange() throws Exception {
        Fixture fixture = createFixture();

        OffsetDateTime first = OffsetDateTime.now().plusDays(1).withNano(0);
        OffsetDateTime second = first.plusDays(1);
        OffsetDateTime third = first.plusDays(2);

        createOccurrence(fixture, first);
        createOccurrence(fixture, second);
        createOccurrence(fixture, third);

        mockMvc.perform(get(occurrencesUrl(fixture))
                .param("fromDate", second.toString())
                .param("toDate", second.plusHours(1).toString())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].startsAt").value(second.toString()));
    }

    @Test
    void getOccurrences_shouldReturnRequestedPage() throws Exception {
        Fixture fixture = createFixture();

        OffsetDateTime first = OffsetDateTime.now().plusDays(1).withNano(0);
        OffsetDateTime second = first.plusDays(1);
        OffsetDateTime third = first.plusDays(2);

        createOccurrence(fixture, first);
        createOccurrence(fixture, second);
        createOccurrence(fixture, third);

        mockMvc.perform(get(occurrencesUrl(fixture))
                .param("page", "1")
                .param("size", "1")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].startsAt").value(second.toString()))
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void getOccurrences_shouldReturnBadRequest_whenDateRangeIsInvalid() throws Exception {
        Fixture fixture = createFixture();

        OffsetDateTime fromDate = OffsetDateTime.now().plusDays(2);
        OffsetDateTime toDate = fromDate.minusDays(1);

        mockMvc.perform(get(occurrencesUrl(fixture))
                .param("fromDate", fromDate.toString())
                .param("toDate", toDate.toString())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getOccurrences_shouldReturnBadRequest_whenPageSizeExceedsLimit() throws Exception {
        Fixture fixture = createFixture();

        mockMvc.perform(get(occurrencesUrl(fixture))
                .param("size", "101")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fixture.token()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getOccurrences_shouldReturnUnauthorized_withoutToken() throws Exception {
        mockMvc.perform(get(occurrencesUrl(
                UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isUnauthorized());
    }

    private Fixture createFixture() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID taskId = createTask(token, householdId);

        return new Fixture(token, householdId, taskId);
    }

    private TaskOccurrence createOccurrence(Fixture fixture, OffsetDateTime startsAt) {
        TaskOccurrence occurrence = new TaskOccurrence(
                UUID.randomUUID(),
                fixture.householdId(),
                fixture.taskId(),
                startsAt,
                startsAt.plusHours(1));

        return occurrenceRepository.save(occurrence);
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
                            "title": "Tarea de prueba",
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

    private String occurrencesUrl(Fixture fixture) {
        return occurrencesUrl(fixture.householdId(), fixture.taskId());
    }

    private String occurrencesUrl(UUID householdId, UUID taskId) {
        return "/api/v1/households/" + householdId
                + "/tasks/" + taskId + "/occurrences";
    }

    private record Fixture(
            String token,
            UUID householdId,
            UUID taskId) {
    }

}
