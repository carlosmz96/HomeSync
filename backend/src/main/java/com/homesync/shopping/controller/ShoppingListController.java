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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.homesync.shopping.dto.CreateShoppingListRequest;
import com.homesync.shopping.dto.ShoppingListResponse;
import com.homesync.shopping.dto.UpdateShoppingListRequest;
import com.homesync.shopping.service.ShoppingListService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/households/{householdId}/shopping-lists")
@RequiredArgsConstructor
public class ShoppingListController {

    private final ShoppingListService shoppingListService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShoppingListResponse createList(
            @PathVariable UUID householdId,
            @Valid @RequestBody CreateShoppingListRequest request) {

        return shoppingListService.createList(householdId, request);
    }

    @PostMapping("/{listId}/reuse")
    @ResponseStatus(HttpStatus.CREATED)
    public ShoppingListResponse reuseList(
            @PathVariable UUID householdId,
            @PathVariable UUID listId) {

        return shoppingListService.reuseList(householdId, listId);
    }

    @GetMapping
    public List<ShoppingListResponse> getActiveLists(@PathVariable UUID householdId) {
        return shoppingListService.getActiveLists(householdId);
    }

    @GetMapping("/archived")
    public List<ShoppingListResponse> getArchivedLists(@PathVariable UUID householdId) {
        return shoppingListService.getArchivedLists(householdId);
    }

    @GetMapping("/{listId}")
    public ShoppingListResponse getList(@PathVariable UUID householdId, @PathVariable UUID listId) {
        return shoppingListService.getList(householdId, listId);
    }

    @PatchMapping("/{listId}")
    public ShoppingListResponse renameList(
            @PathVariable UUID householdId,
            @PathVariable UUID listId,
            @Valid @RequestBody UpdateShoppingListRequest request) {

        return shoppingListService.renameList(householdId, listId, request);
    }

    @DeleteMapping("/{listId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archiveList(@PathVariable UUID householdId, @PathVariable UUID listId) {
        shoppingListService.archiveList(householdId, listId);
    }

    @PostMapping("/{listId}/restore")
    public ShoppingListResponse restoreList(
            @PathVariable UUID householdId,
            @PathVariable UUID listId) {

        return shoppingListService.restoreList(householdId, listId);
    }

}