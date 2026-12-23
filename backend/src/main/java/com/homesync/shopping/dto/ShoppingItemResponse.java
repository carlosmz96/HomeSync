package com.homesync.shopping.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.homesync.shopping.entity.ShoppingItem;

public record ShoppingItemResponse(
        UUID id,
        UUID householdId,
        UUID shoppingListId,
        String name,
        BigDecimal quantity,
        String unit,
        String category,
        String note,
        boolean purchased,
        UUID createdBy,
        UUID purchasedBy,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        OffsetDateTime purchasedAt) {

    public static ShoppingItemResponse from(ShoppingItem item) {
        return new ShoppingItemResponse(
                item.getId(),
                item.getHouseholdId(),
                item.getShoppingListId(),
                item.getName(),
                item.getQuantity(),
                item.getUnit(),
                item.getCategory(),
                item.getNote(),
                item.isPurchased(),
                item.getCreatedBy(),
                item.getPurchasedBy(),
                item.getCreatedAt(),
                item.getUpdatedAt(),
                item.getPurchasedAt());
    }

}