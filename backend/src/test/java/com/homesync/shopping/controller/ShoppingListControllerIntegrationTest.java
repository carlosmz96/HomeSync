package com.homesync.shopping.controller;

import static com.homesync.shared.security.CsrfTestSupport.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Assertions;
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
class ShoppingListControllerIntegrationTest {

    private final MockMvc mockMvc;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Test
    void createList_shouldReturnCreated_whenRequestIsValid() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        mockMvc.perform(post(
                "/api/v1/households/{householdId}/shopping-lists",
                householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Compra semanal"
                        }
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.householdId").value(householdId.toString()))
                .andExpect(jsonPath("$.name").value("Compra semanal"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void createList_shouldReturnBadRequest_whenNameIsBlank() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        mockMvc.perform(post(
                "/api/v1/households/{householdId}/shopping-lists",
                householdId)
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
    void archiveList_shouldArchiveList() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        MvcResult result = mockMvc.perform(post(
                "/api/v1/households/{householdId}/shopping-lists",
                householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Compra semanal"
                        }
                        """))
                .andExpect(status().isCreated())
                .andReturn();

        UUID listId = UUID.fromString(JsonPath.read(
                result.getResponse().getContentAsString(), "$.id"));

        mockMvc.perform(delete(
                "/api/v1/households/{householdId}/shopping-lists/{listId}",
                householdId, listId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(
                "/api/v1/households/{householdId}/shopping-lists/archived",
                householdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(listId.toString()))
                .andExpect(jsonPath("$[0].status").value("ARCHIVED"))
                .andExpect(jsonPath("$[0].archivedAt").isNotEmpty());
    }

    @Test
    void reuseList_shouldCreateNewActiveList() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        MvcResult result = mockMvc.perform(post(
                "/api/v1/households/{householdId}/shopping-lists",
                householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Compra semanal"
                        }
                        """))
                .andExpect(status().isCreated())
                .andReturn();

        UUID originalListId = UUID.fromString(JsonPath.read(
                result.getResponse().getContentAsString(), "$.id"));

        MvcResult reuseResult = mockMvc.perform(post(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/reuse",
                householdId, originalListId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Compra semanal"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        UUID newListId = UUID.fromString(JsonPath.read(
                reuseResult.getResponse().getContentAsString(), "$.id"));

        Assertions.assertNotEquals(originalListId, newListId);

        mockMvc.perform(get(
                "/api/v1/households/{householdId}/shopping-lists/archived",
                householdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(originalListId.toString()));
    }

    @Test
    void getActiveLists_shouldReturnOnlyActiveLists() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        mockMvc.perform(post("/api/v1/households/{householdId}/shopping-lists", householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Compra semanal"
                        }
                        """))
                .andExpect(status().isCreated());

        mockMvc.perform(
                get("/api/v1/households/{householdId}/shopping-lists", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Compra semanal"))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"));
    }

    @Test
    void getList_shouldReturnList_whenListExists() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        MvcResult createResult = mockMvc.perform(
                post("/api/v1/households/{householdId}/shopping-lists", householdId)
                        .with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Compra semanal"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        UUID listId = UUID.fromString(JsonPath.read(
                createResult.getResponse().getContentAsString(), "$.id"));

        mockMvc.perform(
                get("/api/v1/households/{householdId}/shopping-lists/{listId}",
                        householdId, listId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listId.toString()))
                .andExpect(jsonPath("$.name").value("Compra semanal"));
    }

    @Test
    void renameList_shouldUpdateName_whenListIsActive() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        MvcResult createResult = mockMvc.perform(
                post("/api/v1/households/{householdId}/shopping-lists", householdId)
                        .with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Compra semanal"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        UUID listId = UUID.fromString(JsonPath.read(
                createResult.getResponse().getContentAsString(), "$.id"));

        mockMvc.perform(
                patch("/api/v1/households/{householdId}/shopping-lists/{listId}",
                        householdId, listId)
                        .with(csrf())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Compra mensual"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listId.toString()))
                .andExpect(jsonPath("$.name").value("Compra mensual"));
    }

    @Test
    void getActiveLists_shouldReturnNotFound_whenUserIsNotMember() throws Exception {
        User owner = createUser();
        String ownerToken = jwtService.generateToken(owner);
        UUID householdId = createHousehold(ownerToken);

        User outsider = createUser();
        String outsiderToken = jwtService.generateToken(outsider);

        mockMvc.perform(
                get("/api/v1/households/{householdId}/shopping-lists", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void restoreList_shouldRestoreArchivedList() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);

        MvcResult createResult = mockMvc.perform(post(
                "/api/v1/households/{householdId}/shopping-lists",
                householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Compra semanal"
                        }
                        """))
                .andExpect(status().isCreated())
                .andReturn();

        UUID listId = UUID.fromString(JsonPath.read(
                createResult.getResponse().getContentAsString(), "$.id"));

        mockMvc.perform(delete(
                "/api/v1/households/{householdId}/shopping-lists/{listId}",
                householdId, listId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(post(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/restore",
                householdId, listId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listId.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.archivedAt").isEmpty());

        // Verify that the list is available again among active lists.
        mockMvc.perform(get(
                "/api/v1/households/{householdId}/shopping-lists",
                householdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(listId.toString()));

        // Verify that the list is no longer archived.
        mockMvc.perform(get(
                "/api/v1/households/{householdId}/shopping-lists/archived",
                householdId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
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

        String householdId = JsonPath.read(
                result.getResponse().getContentAsString(), "$.id");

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
