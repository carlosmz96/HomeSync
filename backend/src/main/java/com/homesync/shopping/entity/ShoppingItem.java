package com.homesync.shopping.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "shopping_items")
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class ShoppingItem {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Europe/Madrid");

    @Id
    private UUID id;

    @Column(name = "household_id", nullable = false)
    private UUID householdId;

    @Column(name = "shopping_list_id", nullable = false)
    private UUID shoppingListId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(precision = 10, scale = 2)
    private BigDecimal quantity;

    @Column(length = 30)
    private String unit;

    @Column(length = 60)
    private String category;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "is_purchased", nullable = false)
    private boolean purchased;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "purchased_by")
    private UUID purchasedBy;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "purchased_at")
    private OffsetDateTime purchasedAt;

    public ShoppingItem(
            UUID id,
            UUID householdId,
            UUID shoppingListId,
            UUID createdBy,
            String name,
            BigDecimal quantity,
            String unit,
            String category,
            String note) {

        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);

        this.id = id;
        this.householdId = householdId;
        this.shoppingListId = shoppingListId;
        this.createdBy = createdBy;
        this.name = name.trim();
        this.quantity = quantity;
        this.unit = unit;
        this.category = category;
        this.note = note;
        this.purchased = false;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateDetails(
            String name,
            BigDecimal quantity,
            String unit,
            String category,
            String note) {

        this.name = name.trim();
        this.quantity = quantity;
        this.unit = unit;
        this.category = category;
        this.note = note;
        this.updatedAt = OffsetDateTime.now(DEFAULT_ZONE);
    }

    public void markPurchased(UUID userId) {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);

        this.purchased = true;
        this.purchasedBy = userId;
        this.purchasedAt = now;
        this.updatedAt = now;
    }

    public void markPending() {
        this.purchased = false;
        this.purchasedBy = null;
        this.purchasedAt = null;
        this.updatedAt = OffsetDateTime.now(DEFAULT_ZONE);
    }

    public ShoppingItem copyToList(
            UUID newId,
            UUID newShoppingListId,
            UUID newCreatedBy) {

        return new ShoppingItem(
                newId,
                this.householdId,
                newShoppingListId,
                newCreatedBy,
                this.name,
                this.quantity,
                this.unit,
                this.category,
                this.note);
    }

}