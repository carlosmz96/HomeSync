package com.homesync.task.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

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
class TaskControllerIntegrationTest {

    private final MockMvc mockMvc;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Test
    void createTask_shouldReturnCreated_whenRequestIsValid() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        mockMvc.perform(post("/api/v1/households/{householdId}/tasks", householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "title": "Limpiar la cocina",
                            "description": "Limpiar encimera y electrodomésticos",
                            "priority": "HIGH"
                        }
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.householdId").value(householdId.toString()))
                .andExpect(jsonPath("$.title").value("Limpiar la cocina"))
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void createTask_shouldReturnBadRequest_whenTitleIsBlank() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        mockMvc.perform(post("/api/v1/households/{householdId}/tasks", householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "title": "   ",
                            "description": "Descripción",
                            "priority": "MEDIUM"
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Error de validación"));
    }

    @Test
    void createTask_shouldReturnUnauthorized_withoutToken() throws Exception {
        mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks",
                UUID.randomUUID())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "title": "Una tarea",
                            "priority": "MEDIUM"
                        }
                        """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void restoreTask_shouldReturnNotFound_whenTaskDoesNotExist() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID taskId = UUID.randomUUID();

        mockMvc.perform(patch(
                "/api/v1/households/{householdId}/tasks/{taskId}/restore",
                householdId,
                taskId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Tarea no encontrada"))
                .andExpect(jsonPath("$.detail")
                        .value("La tarea solicitada no existe o no está disponible."));
    }

    @Test
    void getArchivedTasks_shouldReturnArchivedTasks() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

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

        UUID taskId = UUID.fromString(JsonPath.read(
                result.getResponse().getContentAsString(), "$.id"));

        mockMvc.perform(delete(
                "/api/v1/households/{householdId}/tasks/{taskId}",
                householdId, taskId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(
                "/api/v1/households/{householdId}/tasks/archived",
                householdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(taskId.toString()))
                .andExpect(jsonPath("$[0].title").value("Limpiar la cocina"))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].archivedAt").isNotEmpty());
    }

    @Test
    void restoreTask_shouldRestorePendingTask() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        MvcResult result = mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks", householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "title": "Limpiar el salón",
                            "priority": "HIGH"
                        }
                        """))
                .andExpect(status().isCreated())
                .andReturn();

        UUID taskId = UUID.fromString(JsonPath.read(
                result.getResponse().getContentAsString(), "$.id"));

        mockMvc.perform(delete(
                "/api/v1/households/{householdId}/tasks/{taskId}",
                householdId, taskId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(patch(
                "/api/v1/households/{householdId}/tasks/{taskId}/restore",
                householdId, taskId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.archivedAt").value(
                        org.hamcrest.Matchers.nullValue()));

        // La tarea vuelve al listado activo.
        mockMvc.perform(get(
                "/api/v1/households/{householdId}/tasks",
                householdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(taskId.toString()));

        // Ya no aparece en el listado de archivadas.
        mockMvc.perform(get(
                "/api/v1/households/{householdId}/tasks/archived",
                householdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void restoreTask_shouldPreserveCompletedStatus_whenTaskIsRestored() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        MvcResult result = mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks", householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "title": "Limpiar el baño",
                            "priority": "HIGH"
                        }
                        """))
                .andExpect(status().isCreated())
                .andReturn();

        UUID taskId = UUID.fromString(JsonPath.read(
                result.getResponse().getContentAsString(), "$.id"));

        mockMvc.perform(patch(
                "/api/v1/households/{householdId}/tasks/{taskId}/status",
                householdId, taskId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "status": "COMPLETED"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt").isNotEmpty());

        mockMvc.perform(delete(
                "/api/v1/households/{householdId}/tasks/{taskId}",
                householdId, taskId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(patch(
                "/api/v1/households/{householdId}/tasks/{taskId}/restore",
                householdId, taskId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.completedAt").isNotEmpty())
                .andExpect(jsonPath("$.archivedAt").value(
                        org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void getArchivedTasks_shouldReturnForbidden_whenUserIsNotMember() throws Exception {
        User owner = createUser();
        String ownerToken = jwtService.generateToken(owner);
        UUID householdId = createHousehold(ownerToken);

        User outsider = createUser();
        String outsiderToken = jwtService.generateToken(outsider);

        mockMvc.perform(get(
                "/api/v1/households/{householdId}/tasks/archived",
                householdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
                .andExpect(status().isNotFound());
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
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andReturn();

        String householdId = JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.id");

        return UUID.fromString(householdId);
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
