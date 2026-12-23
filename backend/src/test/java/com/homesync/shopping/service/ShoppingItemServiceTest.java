package com.homesync.shopping.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.homesync.household.service.HouseholdService;
import com.homesync.shared.security.CurrentUserService;
import com.homesync.shopping.dto.CreateShoppingItemRequest;
import com.homesync.shopping.dto.ShoppingItemFilter;
import com.homesync.shopping.dto.UpdateShoppingItemRequest;
import com.homesync.shopping.entity.ShoppingItem;
import com.homesync.shopping.entity.ShoppingList;
import com.homesync.shopping.exception.ShoppingItemNotFoundException;
import com.homesync.shopping.exception.ShoppingListNotFoundException;
import com.homesync.shopping.repository.ShoppingItemRepository;
import com.homesync.shopping.repository.ShoppingListRepository;

@ExtendWith(MockitoExtension.class)
class ShoppingItemServiceTest {

    @Mock
    private ShoppingItemRepository shoppingItemRepository;

    @Mock
    private ShoppingListRepository shoppingListRepository;

    @Mock
    private HouseholdService householdService;

    @Mock
    private CurrentUserService currentUserService;

    @InjectMocks
    private ShoppingItemService shoppingItemService;

    private UUID householdId;
    private UUID userId;
    private UUID listId;
    private UUID itemId;

    @BeforeEach
    void setUp() {
        householdId = UUID.randomUUID();
        userId = UUID.randomUUID();
        listId = UUID.randomUUID();
        itemId = UUID.randomUUID();
    }

    @Test
    void createItem_shouldCreatePendingItem() {
        when(shoppingListRepository.findByIdAndHouseholdId(listId, householdId))
                .thenReturn(Optional.of(createList()));

        when(currentUserService.getCurrentUserId()).thenReturn(userId);

        when(shoppingItemRepository.save(any(ShoppingItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = shoppingItemService.createItem(
                householdId,
                listId,
                new CreateShoppingItemRequest(
                        "Leche",
                        new BigDecimal("2.00"),
                        "litros",
                        "Lácteos",
                        "Semidesnatada"));

        assertNotNull(response);
        assertEquals(householdId, response.householdId());
        assertEquals(listId, response.shoppingListId());
        assertEquals(userId, response.createdBy());
        assertEquals("Leche", response.name());
        assertEquals(new BigDecimal("2.00"), response.quantity());
        assertFalse(response.purchased());

        verify(householdService).getHouseholdById(householdId);
        verify(shoppingItemRepository).save(any(ShoppingItem.class));
    }

    @Test
    void getItems_shouldReturnAllItems() {
        ShoppingItem item = createItem();

        mockActiveList();
        when(shoppingItemRepository
                .findByHouseholdIdAndShoppingListIdOrderByCreatedAtAsc(householdId, listId))
                .thenReturn(List.of(item));

        var result = shoppingItemService.getItems(
                householdId, listId, ShoppingItemFilter.ALL);

        assertEquals(1, result.size());
        assertEquals(itemId, result.get(0).id());

        verify(shoppingItemRepository)
                .findByHouseholdIdAndShoppingListIdOrderByCreatedAtAsc(householdId, listId);
    }

    @Test
    void getItems_shouldReturnPendingItems() {
        ShoppingItem item = createItem();

        mockActiveList();
        when(shoppingItemRepository
                .findByHouseholdIdAndShoppingListIdAndPurchasedOrderByCreatedAtAsc(
                        householdId, listId, false))
                .thenReturn(List.of(item));

        var result = shoppingItemService.getItems(
                householdId, listId, ShoppingItemFilter.PENDING);

        assertEquals(1, result.size());
        assertFalse(result.get(0).purchased());

        verify(shoppingItemRepository)
                .findByHouseholdIdAndShoppingListIdAndPurchasedOrderByCreatedAtAsc(
                        householdId, listId, false);
    }

    @Test
    void getItems_shouldReturnPurchasedItems() {
        ShoppingItem item = createItem();
        item.markPurchased(userId);

        mockActiveList();
        when(shoppingItemRepository
                .findByHouseholdIdAndShoppingListIdAndPurchasedOrderByCreatedAtAsc(
                        householdId, listId, true))
                .thenReturn(List.of(item));

        var result = shoppingItemService.getItems(
                householdId, listId, ShoppingItemFilter.PURCHASED);

        assertEquals(1, result.size());
        assertEquals(true, result.get(0).purchased());

        verify(shoppingItemRepository)
                .findByHouseholdIdAndShoppingListIdAndPurchasedOrderByCreatedAtAsc(
                        householdId, listId, true);
    }

    @Test
    void getItems_shouldAllowArchivedLists() {
        ShoppingList archivedList = createList();
        archivedList.archive();

        when(shoppingListRepository.findByIdAndHouseholdId(listId, householdId))
                .thenReturn(Optional.of(archivedList));

        when(shoppingItemRepository
                .findByHouseholdIdAndShoppingListIdOrderByCreatedAtAsc(householdId, listId))
                .thenReturn(List.of(createItem()));

        var result = shoppingItemService.getItems(
                householdId, listId, ShoppingItemFilter.ALL);

        assertEquals(1, result.size());
    }

    @Test
    void updateItem_shouldUpdateItemDetails() {
        ShoppingItem item = createItem();
        mockActiveList();
        mockItem(item);

        var response = shoppingItemService.updateItem(
                householdId,
                listId,
                itemId,
                new UpdateShoppingItemRequest(
                        "Leche entera",
                        new BigDecimal("3.00"),
                        "litros",
                        "Lácteos",
                        "Nueva nota"));

        assertEquals("Leche entera", response.name());
        assertEquals(new BigDecimal("3.00"), response.quantity());
        assertEquals("Nueva nota", response.note());
    }

    @Test
    void markPurchased_shouldSetPurchaseInformation() {
        ShoppingItem item = createItem();
        mockActiveList();
        mockItem(item);

        when(currentUserService.getCurrentUserId()).thenReturn(userId);

        var response = shoppingItemService.markPurchased(
                householdId, listId, itemId);

        assertEquals(true, response.purchased());
        assertEquals(userId, response.purchasedBy());
        assertNotNull(response.purchasedAt());
    }

    @Test
    void markPending_shouldClearPurchaseInformation() {
        ShoppingItem item = createItem();
        item.markPurchased(userId);

        mockActiveList();
        mockItem(item);

        var response = shoppingItemService.markPending(
                householdId, listId, itemId);

        assertFalse(response.purchased());
        assertNull(response.purchasedBy());
        assertNull(response.purchasedAt());
    }

    @Test
    void deleteItem_shouldDeleteExistingItem() {
        ShoppingItem item = createItem();
        mockActiveList();
        mockItem(item);

        shoppingItemService.deleteItem(householdId, listId, itemId);

        verify(shoppingItemRepository).delete(item);
    }

    @Test
    void updateItem_shouldThrowWhenItemDoesNotExist() {
        mockActiveList();

        when(shoppingItemRepository
                .findByIdAndHouseholdIdAndShoppingListId(itemId, householdId, listId))
                .thenReturn(Optional.empty());

        assertThrows(
                ShoppingItemNotFoundException.class,
                () -> shoppingItemService.updateItem(
                        householdId,
                        listId,
                        itemId,
                        new UpdateShoppingItemRequest(
                                "Leche", null, null, null, null)));
    }

    @Test
    void updateItem_shouldRejectArchivedList() {
        ShoppingList archivedList = createList();
        archivedList.archive();

        when(shoppingListRepository.findByIdAndHouseholdId(listId, householdId))
                .thenReturn(Optional.of(archivedList));

        assertThrows(
                ShoppingListNotFoundException.class,
                () -> shoppingItemService.updateItem(
                        householdId,
                        listId,
                        itemId,
                        new UpdateShoppingItemRequest(
                                "Leche", null, null, null, null)));
    }

    @Test
    void createItem_shouldRejectUnauthorizedHousehold() {
        when(householdService.getHouseholdById(householdId))
                .thenThrow(new RuntimeException("Access denied"));

        assertThrows(
                RuntimeException.class,
                () -> shoppingItemService.createItem(
                        householdId,
                        listId,
                        new CreateShoppingItemRequest(
                                "Leche",
                                new BigDecimal("2.00"),
                                "litros",
                                "Lácteos",
                                null)));

        verifyNoInteractions(shoppingListRepository);
        verifyNoInteractions(shoppingItemRepository);
        verifyNoInteractions(currentUserService);
    }

    @Test
    void getItems_shouldRejectUnauthorizedHousehold() {
        when(householdService.getHouseholdById(householdId))
                .thenThrow(new RuntimeException("Access denied"));

        assertThrows(
                RuntimeException.class,
                () -> shoppingItemService.getItems(
                        householdId,
                        listId,
                        ShoppingItemFilter.ALL));

        verifyNoInteractions(shoppingListRepository);
        verifyNoInteractions(shoppingItemRepository);
        verifyNoInteractions(currentUserService);
    }

    @Test
    void updateItem_shouldRejectUnauthorizedHousehold() {
        when(householdService.getHouseholdById(householdId))
                .thenThrow(new RuntimeException("Access denied"));

        assertThrows(
                RuntimeException.class,
                () -> shoppingItemService.updateItem(
                        householdId,
                        listId,
                        itemId,
                        new UpdateShoppingItemRequest(
                                "Leche entera",
                                null,
                                null,
                                null,
                                null)));

        verifyNoInteractions(shoppingListRepository);
        verifyNoInteractions(shoppingItemRepository);
        verifyNoInteractions(currentUserService);
    }

    private ShoppingList createList() {
        return new ShoppingList(
                listId,
                householdId,
                userId,
                "Compra semanal");
    }

    private ShoppingItem createItem() {
        return new ShoppingItem(
                itemId,
                householdId,
                listId,
                userId,
                "Leche",
                new BigDecimal("2.00"),
                "litros",
                "Lácteos",
                "Semidesnatada");
    }

    private void mockActiveList() {
        when(shoppingListRepository.findByIdAndHouseholdId(listId, householdId))
                .thenReturn(Optional.of(createList()));
    }

    private void mockItem(ShoppingItem item) {
        when(shoppingItemRepository
                .findByIdAndHouseholdIdAndShoppingListId(itemId, householdId, listId))
                .thenReturn(Optional.of(item));
    }

}
