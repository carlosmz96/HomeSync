package com.homesync.shopping.entity;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "shopping_lists")
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class ShoppingList {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Europe/Madrid");

    @Id
    private UUID id;

    @Column(name = "household_id", nullable = false)
    private UUID householdId;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ShoppingListStatus status = ShoppingListStatus.ACTIVE;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "archived_at")
    private OffsetDateTime archivedAt;

    public ShoppingList(UUID id, UUID householdId, UUID createdBy, String name) {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);

        this.id = id;
        this.householdId = householdId;
        this.createdBy = createdBy;
        this.name = name.trim();
        this.status = ShoppingListStatus.ACTIVE;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void rename(String name) {
        this.name = name.trim();
        this.updatedAt = OffsetDateTime.now(DEFAULT_ZONE);
    }

    public void archive() {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);

        this.status = ShoppingListStatus.ARCHIVED;
        this.archivedAt = now;
        this.updatedAt = now;
    }

    public void restore() {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);

        this.status = ShoppingListStatus.ACTIVE;
        this.archivedAt = null;
        this.updatedAt = now;
    }

}