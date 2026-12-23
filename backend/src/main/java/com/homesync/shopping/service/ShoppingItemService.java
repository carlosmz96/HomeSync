package com.homesync.shopping.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homesync.household.service.HouseholdService;
import com.homesync.shared.security.CurrentUserService;
import com.homesync.shopping.dto.CreateShoppingItemRequest;
import com.homesync.shopping.dto.ShoppingItemFilter;
import com.homesync.shopping.dto.ShoppingItemResponse;
import com.homesync.shopping.dto.UpdateShoppingItemRequest;
import com.homesync.shopping.entity.ShoppingItem;
import com.homesync.shopping.entity.ShoppingList;
import com.homesync.shopping.entity.ShoppingListStatus;
import com.homesync.shopping.exception.ShoppingItemNotFoundException;
import com.homesync.shopping.exception.ShoppingListNotFoundException;
import com.homesync.shopping.repository.ShoppingItemRepository;
import com.homesync.shopping.repository.ShoppingListRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ShoppingItemService {

    private final ShoppingItemRepository shoppingItemRepository;
    private final ShoppingListRepository shoppingListRepository;
    private final HouseholdService householdService;
    private final CurrentUserService currentUserService;

    @Transactional
    public ShoppingItemResponse createItem(UUID householdId, UUID listId, CreateShoppingItemRequest request) {
        householdService.getHouseholdById(householdId);
        findActiveList(householdId, listId);

        ShoppingItem item = new ShoppingItem(
                UUID.randomUUID(),
                householdId,
                listId,
                currentUserService.getCurrentUserId(),
                request.name(),
                request.quantity(),
                request.unit(),
                request.category(),
                request.note());

        return ShoppingItemResponse.from(shoppingItemRepository.save(item));
    }

    @Transactional(readOnly = true)
    public List<ShoppingItemResponse> getItems(UUID householdId, UUID listId, ShoppingItemFilter filter) {
        householdService.getHouseholdById(householdId);
        findList(householdId, listId);

        List<ShoppingItem> items = switch (filter) {
        case ALL -> shoppingItemRepository
                .findByHouseholdIdAndShoppingListIdOrderByCreatedAtAsc(householdId, listId);

        case PENDING -> shoppingItemRepository
                .findByHouseholdIdAndShoppingListIdAndPurchasedOrderByCreatedAtAsc(householdId, listId, false);

        case PURCHASED -> shoppingItemRepository
                .findByHouseholdIdAndShoppingListIdAndPurchasedOrderByCreatedAtAsc(householdId, listId, true);
        };

        return items.stream().map(ShoppingItemResponse::from).toList();
    }

    @Transactional
    public ShoppingItemResponse updateItem(
            UUID householdId,
            UUID listId,
            UUID itemId,
            UpdateShoppingItemRequest request) {

        householdService.getHouseholdById(householdId);
        findActiveList(householdId, listId);

        ShoppingItem item = findItem(householdId, listId, itemId);

        item.updateDetails(
                request.name(),
                request.quantity(),
                request.unit(),
                request.category(),
                request.note());

        return ShoppingItemResponse.from(item);
    }

    @Transactional
    public ShoppingItemResponse markPurchased(UUID householdId, UUID listId, UUID itemId) {
        householdService.getHouseholdById(householdId);
        findActiveList(householdId, listId);

        ShoppingItem item = findItem(householdId, listId, itemId);
        item.markPurchased(currentUserService.getCurrentUserId());

        return ShoppingItemResponse.from(item);
    }

    @Transactional
    public ShoppingItemResponse markPending(UUID householdId, UUID listId, UUID itemId) {
        householdService.getHouseholdById(householdId);
        findActiveList(householdId, listId);

        ShoppingItem item = findItem(householdId, listId, itemId);
        item.markPending();

        return ShoppingItemResponse.from(item);
    }

    @Transactional
    public void deleteItem(UUID householdId, UUID listId, UUID itemId) {
        householdService.getHouseholdById(householdId);
        findActiveList(householdId, listId);

        ShoppingItem item = findItem(householdId, listId, itemId);

        shoppingItemRepository.delete(item);
    }

    private ShoppingList findList(UUID householdId, UUID listId) {
        return shoppingListRepository
                .findByIdAndHouseholdId(listId, householdId)
                .orElseThrow(() -> new ShoppingListNotFoundException(listId));
    }

    private ShoppingList findActiveList(UUID householdId, UUID listId) {
        ShoppingList list = shoppingListRepository
                .findByIdAndHouseholdId(listId, householdId)
                .orElseThrow(() -> new ShoppingListNotFoundException(listId));

        if (list.getStatus() != ShoppingListStatus.ACTIVE) {
            throw new ShoppingListNotFoundException(listId);
        }

        return list;
    }

    private ShoppingItem findItem(UUID householdId, UUID listId, UUID itemId) {
        return shoppingItemRepository
                .findByIdAndHouseholdIdAndShoppingListId(itemId, householdId, listId)
                .orElseThrow(() -> new ShoppingItemNotFoundException(itemId));
    }

}