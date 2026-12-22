package com.homesync.task.controller;

import static com.homesync.shared.security.CsrfTestSupport.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;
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

import jakarta.persistence.EntityManager;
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
    private final EntityManager entityManager;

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

    @Test
    void assignTask_shouldReturnCreated_whenMemberIsActive() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        // Crear tarea
        MvcResult taskResult = mockMvc.perform(post(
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
                taskResult.getResponse().getContentAsString(),
                "$.id"));

        // Obtener el membershipId del usuario del hogar
        MvcResult membersResult = mockMvc.perform(get(
                "/api/v1/households/{householdId}/members", householdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();

        UUID membershipId = UUID.fromString(JsonPath.read(
                membersResult.getResponse().getContentAsString(),
                "$[0].membershipId"));

        // Asignar miembro a la tarea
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
                .andExpect(jsonPath("$.membershipId").value(membershipId.toString()))
                .andExpect(jsonPath("$.assignedAt").isNotEmpty());
    }

    @Test
    void getTaskAssignments_shouldReturnAssignedMembers() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        MvcResult taskResult = mockMvc.perform(post(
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
                taskResult.getResponse().getContentAsString(), "$.id"));

        MvcResult membersResult = mockMvc.perform(get(
                "/api/v1/households/{householdId}/members", householdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();

        UUID membershipId = UUID.fromString(JsonPath.read(
                membersResult.getResponse().getContentAsString(),
                "$[0].membershipId"));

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
                .andExpect(status().isCreated());

        mockMvc.perform(get(
                "/api/v1/households/{householdId}/tasks/{taskId}/assignments",
                householdId, taskId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].membershipId").value(membershipId.toString()))
                .andExpect(jsonPath("$[0].taskId").value(taskId.toString()));
    }

    @Test
    void unassignTask_shouldReturnNoContentAndRemoveAssignment() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        // Crear tarea
        MvcResult taskResult = mockMvc.perform(post(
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
                taskResult.getResponse().getContentAsString(), "$.id"));

        // Obtener membershipId
        MvcResult membersResult = mockMvc.perform(get(
                "/api/v1/households/{householdId}/members", householdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();

        UUID membershipId = UUID.fromString(JsonPath.read(
                membersResult.getResponse().getContentAsString(),
                "$[0].membershipId"));

        // Asignar miembro
        MvcResult assignmentResult = mockMvc.perform(post(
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
                .andReturn();

        UUID assignmentId = UUID.fromString(JsonPath.read(
                assignmentResult.getResponse().getContentAsString(), "$.id"));

        // Desasignar miembro
        mockMvc.perform(delete(
                "/api/v1/households/{householdId}/tasks/{taskId}/assignments/{assignmentId}",
                householdId, taskId, assignmentId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        // Comprobar que ya no aparece entre las asignaciones activas
        mockMvc.perform(get(
                "/api/v1/households/{householdId}/tasks/{taskId}/assignments",
                householdId, taskId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void assignTask_shouldReturnConflict_whenMemberIsAlreadyAssigned() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        MvcResult taskResult = mockMvc.perform(post(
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
                taskResult.getResponse().getContentAsString(), "$.id"));

        MvcResult membersResult = mockMvc.perform(get(
                "/api/v1/households/{householdId}/members", householdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();

        UUID membershipId = UUID.fromString(JsonPath.read(
                membersResult.getResponse().getContentAsString(),
                "$[0].membershipId"));

        String requestBody = """
                {
                    "membershipId": "%s"
                }
                """.formatted(membershipId);

        // Primera asignación: correcta
        mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks/{taskId}/assignments",
                householdId, taskId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated());

        // Segunda asignación: conflicto
        mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks/{taskId}/assignments",
                householdId, taskId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isConflict());
    }

    @Test
    void assignTask_shouldReturnNotFound_whenMemberBelongsToAnotherHousehold() throws Exception {
        // Usuario propietario del hogar A
        User userA = createUser();
        String tokenA = jwtService.generateToken(userA);
        UUID householdA = createHousehold(tokenA);

        // Usuario propietario del hogar B
        User userB = createUser();
        String tokenB = jwtService.generateToken(userB);
        UUID householdB = createHousehold(tokenB);

        // Crear tarea en el hogar A
        MvcResult taskResult = mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks", householdA)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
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
                taskResult.getResponse().getContentAsString(), "$.id"));

        // Obtener membresía del usuario B
        MvcResult membersResult = mockMvc.perform(get(
                "/api/v1/households/{householdId}/members", householdB)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andReturn();

        UUID membershipId = UUID.fromString(JsonPath.read(
                membersResult.getResponse().getContentAsString(),
                "$[0].membershipId"));

        // Intentar asignar el miembro B a una tarea del hogar A
        mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks/{taskId}/assignments",
                householdA, taskId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "membershipId": "%s"
                        }
                        """.formatted(membershipId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void assignTask_shouldReturnNotFound_whenMembershipIsInactive() throws Exception {
        // Crear hogar y usuario administrador
        User admin = createUser();
        String adminToken = jwtService.generateToken(admin);
        UUID householdId = createHousehold(adminToken);

        // Crear tarea
        MvcResult taskResult = mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks", householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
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
                taskResult.getResponse().getContentAsString(), "$.id"));

        // Crear segundo usuario
        User member = createUser();
        String memberToken = jwtService.generateToken(member);

        // Administrador genera invitación
        MvcResult invitationResult = mockMvc.perform(post(
                "/api/v1/households/{householdId}/invitations", householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andReturn();

        String invitationToken = JsonPath.read(
                invitationResult.getResponse().getContentAsString(),
                "$.token");

        // Segundo usuario acepta la invitación
        mockMvc.perform(post("/api/v1/households/invitations/accept")
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "token": "%s"
                        }
                        """.formatted(invitationToken)))
                .andExpect(status().isOk());

        // Obtener membershipId antes de abandonar el hogar
        MvcResult membersResult = mockMvc.perform(get(
                "/api/v1/households/{householdId}/members", householdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();

        String membersJson = membersResult.getResponse().getContentAsString();

        List<String> membershipIds = JsonPath.read(
                membersJson,
                "$[?(@.userId == '%s')].membershipId"
                        .formatted(member.getId()));

        UUID membershipId = UUID.fromString(membershipIds.get(0));

        // El segundo usuario abandona el hogar
        mockMvc.perform(delete(
                "/api/v1/households/{householdId}/members/me", householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
                .andExpect(status().isNoContent());

        entityManager.clear();

        // El administrador intenta asignar la membresía inactiva
        mockMvc.perform(post(
                "/api/v1/households/{householdId}/tasks/{taskId}/assignments",
                householdId, taskId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "membershipId": "%s"
                        }
                        """.formatted(membershipId)))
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
