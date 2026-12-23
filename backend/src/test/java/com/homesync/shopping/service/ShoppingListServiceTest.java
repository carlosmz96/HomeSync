package com.homesync.shopping.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.homesync.household.service.HouseholdService;
import com.homesync.shared.security.CurrentUserService;
import com.homesync.shopping.dto.CreateShoppingListRequest;
import com.homesync.shopping.dto.UpdateShoppingListRequest;
import com.homesync.shopping.entity.ShoppingItem;
import com.homesync.shopping.entity.ShoppingList;
import com.homesync.shopping.entity.ShoppingListStatus;
import com.homesync.shopping.exception.ShoppingListNotFoundException;
import com.homesync.shopping.repository.ShoppingItemRepository;
import com.homesync.shopping.repository.ShoppingListRepository;

@ExtendWith(MockitoExtension.class)
class ShoppingListServiceTest {

    @Mock
    private ShoppingListRepository shoppingListRepository;

    @Mock
    private ShoppingItemRepository shoppingItemRepository;

    @Mock
    private HouseholdService householdService;

    @Mock
    private CurrentUserService currentUserService;

    @InjectMocks
    private ShoppingListService shoppingListService;

    private UUID householdId;
    private UUID userId;
    private UUID listId;

    @BeforeEach
    void setUp() {
        householdId = UUID.randomUUID();
        userId = UUID.randomUUID();
        listId = UUID.randomUUID();
    }

    @Test
    void createList_shouldCreateActiveList() {
        when(currentUserService.getCurrentUserId()).thenReturn(userId);

        when(shoppingListRepository.save(any(ShoppingList.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = shoppingListService.createList(
                householdId,
                new CreateShoppingListRequest("Compra semanal"));

        assertNotNull(response);
        assertEquals(householdId, response.householdId());
        assertEquals(userId, response.createdBy());
        assertEquals("Compra semanal", response.name());
        assertEquals(ShoppingListStatus.ACTIVE, response.status());

        verify(householdService).getHouseholdById(householdId);
        verify(shoppingListRepository).save(any(ShoppingList.class));
    }

    @Test
    void getActiveLists_shouldReturnActiveLists() {
        ShoppingList list = createList(ShoppingListStatus.ACTIVE);

        when(shoppingListRepository
                .findByHouseholdIdAndStatusOrderByCreatedAtDesc(
                        householdId, ShoppingListStatus.ACTIVE))
                .thenReturn(List.of(list));

        var result = shoppingListService.getActiveLists(householdId);

        assertEquals(1, result.size());
        assertEquals(listId, result.get(0).id());
        assertEquals("Compra semanal", result.get(0).name());
    }

    @Test
    void getArchivedLists_shouldReturnArchivedLists() {
        ShoppingList list = createList(ShoppingListStatus.ARCHIVED);

        when(shoppingListRepository
                .findByHouseholdIdAndStatusOrderByCreatedAtDesc(
                        householdId, ShoppingListStatus.ARCHIVED))
                .thenReturn(List.of(list));

        var result = shoppingListService.getArchivedLists(householdId);

        assertEquals(1, result.size());
        assertEquals(ShoppingListStatus.ARCHIVED, result.get(0).status());
    }

    @Test
    void renameList_shouldUpdateListName() {
        ShoppingList list = createList(ShoppingListStatus.ACTIVE);

        when(shoppingListRepository.findByIdAndHouseholdId(listId, householdId))
                .thenReturn(Optional.of(list));

        when(shoppingListRepository.save(any(ShoppingList.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = shoppingListService.renameList(
                householdId,
                listId,
                new UpdateShoppingListRequest("Compra mensual"));

        assertEquals("Compra mensual", response.name());

        verify(shoppingListRepository).save(list);
    }

    @Test
    void archiveList_shouldArchiveList() {
        ShoppingList list = createList(ShoppingListStatus.ACTIVE);

        when(shoppingListRepository.findByIdAndHouseholdId(listId, householdId))
                .thenReturn(Optional.of(list));

        shoppingListService.archiveList(householdId, listId);

        assertEquals(ShoppingListStatus.ARCHIVED, list.getStatus());
        assertNotNull(list.getArchivedAt());

        verify(shoppingListRepository).save(list);
    }

    @Test
    void restoreList_shouldRestoreArchivedList() {
        ShoppingList list = createList(ShoppingListStatus.ARCHIVED);

        when(shoppingListRepository.findByIdAndHouseholdId(listId, householdId))
                .thenReturn(Optional.of(list));

        when(shoppingListRepository.save(any(ShoppingList.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = shoppingListService.restoreList(householdId, listId);

        assertEquals(ShoppingListStatus.ACTIVE, response.status());
        assertEquals(ShoppingListStatus.ACTIVE, list.getStatus());
        assertNull(list.getArchivedAt());
        assertNotNull(list.getUpdatedAt());

        verify(householdService).getHouseholdById(householdId);
        verify(shoppingListRepository).save(list);
    }

    @Test
    void restoreList_shouldThrowWhenListIsAlreadyActive() {
        ShoppingList list = createList(ShoppingListStatus.ACTIVE);

        when(shoppingListRepository.findByIdAndHouseholdId(listId, householdId))
                .thenReturn(Optional.of(list));

        assertThrows(
                ShoppingListNotFoundException.class,
                () -> shoppingListService.restoreList(householdId, listId));

        verify(shoppingListRepository, never()).save(any(ShoppingList.class));
    }

    @Test
    void reuseList_shouldCreateNewListAndCopyItemsAsPending() {
        ShoppingList originalList = createList(ShoppingListStatus.ACTIVE);

        ShoppingItem originalItem = new ShoppingItem(
                UUID.randomUUID(),
                householdId,
                listId,
                userId,
                "Leche",
                new BigDecimal("2.00"),
                "litros",
                "Lácteos",
                "Semidesnatada");

        originalItem.markPurchased(userId);

        when(currentUserService.getCurrentUserId()).thenReturn(userId);

        when(shoppingListRepository.findByIdAndHouseholdId(listId, householdId))
                .thenReturn(Optional.of(originalList));

        when(shoppingListRepository.save(any(ShoppingList.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(shoppingItemRepository
                .findByHouseholdIdAndShoppingListIdOrderByCreatedAtAsc(
                        householdId, listId))
                .thenReturn(List.of(originalItem));

        AtomicReference<List<ShoppingItem>> copiedItems = new AtomicReference<>();

        when(shoppingItemRepository.saveAll(any()))
                .thenAnswer(invocation -> {
                    List<ShoppingItem> items = invocation.getArgument(0);
                    copiedItems.set(items);
                    return items;
                });

        var response = shoppingListService.reuseList(householdId, listId);

        assertNotEquals(listId, response.id());
        assertEquals("Compra semanal", response.name());
        assertEquals(ShoppingListStatus.ARCHIVED, originalList.getStatus());

        assertEquals(1, copiedItems.get().size());

        ShoppingItem copiedItem = copiedItems.get().get(0);

        assertNotEquals(originalItem.getId(), copiedItem.getId());
        assertEquals(response.id(), copiedItem.getShoppingListId());
        assertEquals(userId, copiedItem.getCreatedBy());
        assertEquals(originalItem.getName(), copiedItem.getName());
        assertEquals(originalItem.getQuantity(), copiedItem.getQuantity());

        assertFalse(copiedItem.isPurchased());
        assertNull(copiedItem.getPurchasedBy());
        assertNull(copiedItem.getPurchasedAt());

        // El producto original conserva su historial de compra.
        assertEquals(true, originalItem.isPurchased());
        assertNotNull(originalItem.getPurchasedBy());
        assertNotNull(originalItem.getPurchasedAt());
    }

    @Test
    void getList_shouldThrowExceptionWhenListDoesNotExist() {
        when(shoppingListRepository.findByIdAndHouseholdId(listId, householdId))
                .thenReturn(Optional.empty());

        assertThrows(
                ShoppingListNotFoundException.class,
                () -> shoppingListService.getList(householdId, listId));
    }

    @Test
    void reuseList_shouldAllowArchivedList() {
        ShoppingList archivedList = createList(ShoppingListStatus.ARCHIVED);
        archivedList.archive();

        when(shoppingListRepository.findByIdAndHouseholdId(listId, householdId))
                .thenReturn(Optional.of(archivedList));

        when(currentUserService.getCurrentUserId()).thenReturn(userId);

        when(shoppingListRepository.save(any(ShoppingList.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(shoppingItemRepository
                .findByHouseholdIdAndShoppingListIdOrderByCreatedAtAsc(householdId, listId))
                .thenReturn(List.of());

        var response = shoppingListService.reuseList(householdId, listId);

        assertNotNull(response);
        assertNotEquals(listId, response.id());
        assertEquals(ShoppingListStatus.ACTIVE, response.status());

        // La lista original continúa archivada.
        assertEquals(ShoppingListStatus.ARCHIVED, archivedList.getStatus());

        verify(shoppingListRepository).save(any(ShoppingList.class));
    }

    @Test
    void reuseList_shouldAllowEmptyList() {
        mockActiveList();

        when(currentUserService.getCurrentUserId()).thenReturn(userId);

        when(shoppingListRepository.save(any(ShoppingList.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(shoppingItemRepository
                .findByHouseholdIdAndShoppingListIdOrderByCreatedAtAsc(householdId, listId))
                .thenReturn(List.of());

        var response = shoppingListService.reuseList(householdId, listId);

        assertNotNull(response);
        assertNotEquals(listId, response.id());

        verify(shoppingItemRepository).saveAll(List.of());
    }

    @Test
    void reuseList_shouldThrowWhenListDoesNotExist() {
        when(shoppingListRepository.findByIdAndHouseholdId(listId, householdId))
                .thenReturn(Optional.empty());

        assertThrows(
                ShoppingListNotFoundException.class,
                () -> shoppingListService.reuseList(householdId, listId));

        verify(shoppingListRepository, never()).save(any(ShoppingList.class));
        verify(shoppingItemRepository, never()).saveAll(anyList());
    }

    @Test
    void createList_shouldRejectUnauthorizedHousehold() {
        when(householdService.getHouseholdById(householdId))
                .thenThrow(new RuntimeException("Access denied"));

        assertThrows(
                RuntimeException.class,
                () -> shoppingListService.createList(
                        householdId,
                        new CreateShoppingListRequest("Compra semanal")));

        verifyNoInteractions(shoppingListRepository);
        verifyNoInteractions(shoppingItemRepository);
        verifyNoInteractions(currentUserService);
    }

    @Test
    void reuseList_shouldRejectUnauthorizedHousehold() {
        when(householdService.getHouseholdById(householdId))
                .thenThrow(new RuntimeException("Access denied"));

        assertThrows(
                RuntimeException.class,
                () -> shoppingListService.reuseList(householdId, listId));

        verifyNoInteractions(shoppingListRepository);
        verifyNoInteractions(shoppingItemRepository);
        verifyNoInteractions(currentUserService);
    }

    private ShoppingList createList(ShoppingListStatus status) {
        ShoppingList list = new ShoppingList(
                listId,
                householdId,
                userId,
                "Compra semanal");

        if (status == ShoppingListStatus.ARCHIVED) {
            list.archive();
        }

        return list;
    }

    private void mockActiveList() {
        when(shoppingListRepository.findByIdAndHouseholdId(listId, householdId))
                .thenReturn(Optional.of(createList(ShoppingListStatus.ACTIVE)));
    }

}
