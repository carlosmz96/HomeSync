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
class ShoppingItemControllerIntegrationTest {

    private final MockMvc mockMvc;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Test
    void createItem_shouldReturnCreated_whenRequestIsValid() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID listId = createShoppingList(token, householdId);

        mockMvc.perform(post(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items",
                householdId, listId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Leche",
                            "quantity": 2.00,
                            "unit": "litros",
                            "category": "Lácteos",
                            "note": "Semidesnatada"
                        }
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.householdId").value(householdId.toString()))
                .andExpect(jsonPath("$.shoppingListId").value(listId.toString()))
                .andExpect(jsonPath("$.name").value("Leche"))
                .andExpect(jsonPath("$.quantity").value(2.00))
                .andExpect(jsonPath("$.unit").value("litros"))
                .andExpect(jsonPath("$.category").value("Lácteos"))
                .andExpect(jsonPath("$.note").value("Semidesnatada"))
                .andExpect(jsonPath("$.purchased").value(false));
    }

    @Test
    void createItem_shouldReturnBadRequest_whenNameIsBlank() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID listId = createShoppingList(token, householdId);

        mockMvc.perform(post(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items",
                householdId, listId)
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
    void getItems_shouldReturnItemsAccordingToFilter() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID listId = createShoppingList(token, householdId);

        UUID milkId = createShoppingItem(token, householdId, listId, "Leche");
        createShoppingItem(token, householdId, listId, "Pan");

        mockMvc.perform(patch(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items/{itemId}/purchase",
                householdId, listId, milkId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        // Todos los productos.
        mockMvc.perform(get(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items",
                householdId, listId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // Productos pendientes.
        mockMvc.perform(get(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items",
                householdId, listId)
                .param("filter", "PENDING")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Pan"))
                .andExpect(jsonPath("$[0].purchased").value(false));

        // Productos comprados.
        mockMvc.perform(get(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items",
                householdId, listId)
                .param("filter", "PURCHASED")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Leche"))
                .andExpect(jsonPath("$[0].purchased").value(true));
    }

    @Test
    void updateItem_shouldUpdateDetails_whenItemExists() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID listId = createShoppingList(token, householdId);
        UUID itemId = createShoppingItem(token, householdId, listId, "Leche");

        mockMvc.perform(patch(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items/{itemId}",
                householdId, listId, itemId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Leche semidesnatada",
                            "quantity": 2.00,
                            "unit": "litros",
                            "category": "Lácteos",
                            "note": "Marca preferida"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(itemId.toString()))
                .andExpect(jsonPath("$.name").value("Leche semidesnatada"))
                .andExpect(jsonPath("$.quantity").value(2.00))
                .andExpect(jsonPath("$.unit").value("litros"))
                .andExpect(jsonPath("$.category").value("Lácteos"))
                .andExpect(jsonPath("$.note").value("Marca preferida"));
    }

    @Test
    void markPending_shouldResetPurchaseInformation() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID listId = createShoppingList(token, householdId);
        UUID itemId = createShoppingItem(token, householdId, listId, "Leche");

        // Primero marcamos el producto como comprado.
        mockMvc.perform(patch(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items/{itemId}/purchase",
                householdId, listId, itemId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.purchased").value(true))
                .andExpect(jsonPath("$.purchasedBy").isNotEmpty())
                .andExpect(jsonPath("$.purchasedAt").isNotEmpty());

        // Después lo devolvemos a pendiente.
        mockMvc.perform(patch(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items/{itemId}/pending",
                householdId, listId, itemId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.purchased").value(false))
                .andExpect(jsonPath("$.purchasedBy").doesNotExist())
                .andExpect(jsonPath("$.purchasedAt").doesNotExist());
    }

    @Test
    void deleteItem_shouldRemoveItem() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID listId = createShoppingList(token, householdId);
        UUID itemId = createShoppingItem(token, householdId, listId, "Leche");

        mockMvc.perform(delete(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items/{itemId}",
                householdId, listId, itemId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items",
                householdId, listId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void getItems_shouldReturnNotFound_whenUserIsNotMember() throws Exception {
        User owner = createUser();
        String ownerToken = jwtService.generateToken(owner);
        UUID householdId = createHousehold(ownerToken);
        UUID listId = createShoppingList(ownerToken, householdId);

        User outsider = createUser();
        String outsiderToken = jwtService.generateToken(outsider);

        mockMvc.perform(get(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items",
                householdId, listId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void getItems_shouldAllowReadingArchivedList_butRejectModifications() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID listId = createShoppingList(token, householdId);
        UUID itemId = createShoppingItem(token, householdId, listId, "Leche");

        // Archivamos la lista.
        mockMvc.perform(delete(
                "/api/v1/households/{householdId}/shopping-lists/{listId}",
                householdId, listId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        // Podemos consultar sus productos.
        mockMvc.perform(get(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items",
                householdId, listId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(itemId.toString()))
                .andExpect(jsonPath("$[0].name").value("Leche"));

        // No podemos modificar productos de una lista archivada.
        mockMvc.perform(patch(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items/{itemId}/purchase",
                householdId, listId, itemId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateItem_shouldReturnNotFound_whenItemDoesNotExist() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);
        UUID householdId = createHousehold(token);
        UUID listId = createShoppingList(token, householdId);
        UUID itemId = UUID.randomUUID();

        mockMvc.perform(patch(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items/{itemId}",
                householdId, listId, itemId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Leche actualizada"
                        }
                        """))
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
                .andReturn();

        String householdId = JsonPath.read(
                result.getResponse().getContentAsString(), "$.id");

        return UUID.fromString(householdId);
    }

    private UUID createShoppingList(String token, UUID householdId) throws Exception {
        MvcResult result = mockMvc.perform(post(
                "/api/v1/households/{householdId}/shopping-lists",
                householdId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Lista de prueba"
                        }
                        """))
                .andExpect(status().isCreated())
                .andReturn();

        String listId = JsonPath.read(
                result.getResponse().getContentAsString(), "$.id");

        return UUID.fromString(listId);
    }

    private UUID createShoppingItem(
            String token,
            UUID householdId,
            UUID listId,
            String name) throws Exception {

        MvcResult result = mockMvc.perform(post(
                "/api/v1/households/{householdId}/shopping-lists/{listId}/items",
                householdId, listId)
                .with(csrf())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "%s"
                        }
                        """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn();

        String itemId = JsonPath.read(
                result.getResponse().getContentAsString(), "$.id");

        return UUID.fromString(itemId);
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
