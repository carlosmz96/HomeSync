package com.homesync.shopping.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homesync.household.service.HouseholdService;
import com.homesync.shared.security.CurrentUserService;
import com.homesync.shopping.dto.CreateShoppingListRequest;
import com.homesync.shopping.dto.ShoppingListResponse;
import com.homesync.shopping.dto.UpdateShoppingListRequest;
import com.homesync.shopping.entity.ShoppingItem;
import com.homesync.shopping.entity.ShoppingList;
import com.homesync.shopping.entity.ShoppingListStatus;
import com.homesync.shopping.exception.ShoppingListNotFoundException;
import com.homesync.shopping.repository.ShoppingItemRepository;
import com.homesync.shopping.repository.ShoppingListRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ShoppingListService {

    private final ShoppingListRepository shoppingListRepository;
    private final ShoppingItemRepository shoppingItemRepository;

    private final HouseholdService householdService;
    private final CurrentUserService currentUserService;

    @Transactional
    public ShoppingListResponse createList(UUID householdId, CreateShoppingListRequest request) {
        householdService.getHouseholdById(householdId);

        ShoppingList list = new ShoppingList(
                UUID.randomUUID(),
                householdId,
                currentUserService.getCurrentUserId(),
                request.name());

        return ShoppingListResponse.from(shoppingListRepository.save(list));
    }

    @Transactional(readOnly = true)
    public List<ShoppingListResponse> getActiveLists(UUID householdId) {
        householdService.getHouseholdById(householdId);

        return shoppingListRepository
                .findByHouseholdIdAndStatusOrderByCreatedAtDesc(householdId, ShoppingListStatus.ACTIVE)
                .stream()
                .map(ShoppingListResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ShoppingListResponse> getArchivedLists(UUID householdId) {
        householdService.getHouseholdById(householdId);

        return shoppingListRepository
                .findByHouseholdIdAndStatusOrderByCreatedAtDesc(householdId, ShoppingListStatus.ARCHIVED)
                .stream()
                .map(ShoppingListResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ShoppingListResponse getList(UUID householdId, UUID listId) {
        householdService.getHouseholdById(householdId);

        return ShoppingListResponse.from(findList(householdId, listId));
    }

    @Transactional
    public ShoppingListResponse renameList(UUID householdId, UUID listId, UpdateShoppingListRequest request) {
        householdService.getHouseholdById(householdId);

        ShoppingList list = findActiveList(householdId, listId);
        list.rename(request.name());

        return ShoppingListResponse.from(shoppingListRepository.save(list));
    }

    @Transactional
    public void archiveList(UUID householdId, UUID listId) {
        householdService.getHouseholdById(householdId);

        ShoppingList list = findActiveList(householdId, listId);
        list.archive();

        shoppingListRepository.save(list);
    }

    @Transactional
    public ShoppingListResponse restoreList(UUID householdId, UUID listId) {
        householdService.getHouseholdById(householdId);

        ShoppingList list = findList(householdId, listId);

        if (list.getStatus() != ShoppingListStatus.ARCHIVED) {
            throw new ShoppingListNotFoundException(listId);
        }

        list.restore();

        return ShoppingListResponse.from(shoppingListRepository.save(list));
    }

    @Transactional
    public ShoppingListResponse reuseList(UUID householdId, UUID listId) {
        householdService.getHouseholdById(householdId);

        UUID currentUserId = currentUserService.getCurrentUserId();

        // Recuperamos la lista original, esté activa o archivada.
        ShoppingList originalList = findList(householdId, listId);

        // Si está activa, la archivamos.
        if (originalList.getStatus() == ShoppingListStatus.ACTIVE) {
            originalList.archive();
            shoppingListRepository.save(originalList);
        }

        // Creamos una lista nueva con el mismo nombre.
        ShoppingList newList = new ShoppingList(
                UUID.randomUUID(),
                householdId,
                currentUserId,
                originalList.getName());

        shoppingListRepository.save(newList);

        // Recuperamos todos los productos de la lista original.
        List<ShoppingItem> originalItems = shoppingItemRepository
                .findByHouseholdIdAndShoppingListIdOrderByCreatedAtAsc(
                        householdId,
                        listId);

        // Copiamos los productos a la nueva lista.
        List<ShoppingItem> copiedItems = originalItems.stream()
                .map(item -> item.copyToList(
                        UUID.randomUUID(),
                        newList.getId(),
                        currentUserId))
                .toList();

        shoppingItemRepository.saveAll(copiedItems);

        return ShoppingListResponse.from(newList);
    }

    private ShoppingList findList(UUID householdId, UUID listId) {
        return shoppingListRepository
                .findByIdAndHouseholdId(listId, householdId)
                .orElseThrow(() -> new ShoppingListNotFoundException(listId));
    }

    private ShoppingList findActiveList(UUID householdId, UUID listId) {
        ShoppingList list = findList(householdId, listId);

        if (list.getStatus() != ShoppingListStatus.ACTIVE) {
            throw new ShoppingListNotFoundException(listId);
        }

        return list;
    }

}