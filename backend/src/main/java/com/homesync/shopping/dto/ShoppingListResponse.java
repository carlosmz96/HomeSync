package com.homesync.shopping.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.homesync.shopping.entity.ShoppingList;
import com.homesync.shopping.entity.ShoppingListStatus;

public record ShoppingListResponse(
        UUID id,
        UUID householdId,
        UUID createdBy,
        String name,
        ShoppingListStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        OffsetDateTime archivedAt) {
    public static ShoppingListResponse from(ShoppingList list) {
        return new ShoppingListResponse(
                list.getId(),
                list.getHouseholdId(),
                list.getCreatedBy(),
                list.getName(),
                list.getStatus(),
                list.getCreatedAt(),
                list.getUpdatedAt(),
                list.getArchivedAt());
    }
}