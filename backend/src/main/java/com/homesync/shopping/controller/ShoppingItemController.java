package com.homesync.shopping.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.homesync.shopping.dto.CreateShoppingItemRequest;
import com.homesync.shopping.dto.ShoppingItemFilter;
import com.homesync.shopping.dto.ShoppingItemResponse;
import com.homesync.shopping.dto.UpdateShoppingItemRequest;
import com.homesync.shopping.service.ShoppingItemService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/households/{householdId}/shopping-lists/{listId}/items")
@RequiredArgsConstructor
public class ShoppingItemController {

    private final ShoppingItemService shoppingItemService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShoppingItemResponse createItem(
            @PathVariable UUID householdId,
            @PathVariable UUID listId,
            @Valid @RequestBody CreateShoppingItemRequest request) {

        return shoppingItemService.createItem(householdId, listId, request);
    }

    @GetMapping
    public List<ShoppingItemResponse> getItems(
            @PathVariable UUID householdId,
            @PathVariable UUID listId,
            @RequestParam(defaultValue = "ALL") ShoppingItemFilter filter) {

        return shoppingItemService.getItems(householdId, listId, filter);
    }

    @PatchMapping("/{itemId}")
    public ShoppingItemResponse updateItem(
            @PathVariable UUID householdId,
            @PathVariable UUID listId,
            @PathVariable UUID itemId,
            @Valid @RequestBody UpdateShoppingItemRequest request) {

        return shoppingItemService.updateItem(householdId, listId, itemId, request);
    }

    @PatchMapping("/{itemId}/purchase")
    public ShoppingItemResponse markPurchased(
            @PathVariable UUID householdId,
            @PathVariable UUID listId,
            @PathVariable UUID itemId) {

        return shoppingItemService.markPurchased(householdId, listId, itemId);
    }

    @PatchMapping("/{itemId}/pending")
    public ShoppingItemResponse markPending(
            @PathVariable UUID householdId,
            @PathVariable UUID listId,
            @PathVariable UUID itemId) {

        return shoppingItemService.markPending(householdId, listId, itemId);
    }

    @DeleteMapping("/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteItem(
            @PathVariable UUID householdId,
            @PathVariable UUID listId,
            @PathVariable UUID itemId) {

        shoppingItemService.deleteItem(householdId, listId, itemId);
    }

}