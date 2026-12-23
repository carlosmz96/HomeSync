package com.homesync.shopping.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.homesync.shopping.entity.ShoppingItem;

public interface ShoppingItemRepository extends JpaRepository<ShoppingItem, UUID> {

    List<ShoppingItem> findByHouseholdIdAndShoppingListIdOrderByCreatedAtAsc(
            UUID householdId,
            UUID shoppingListId);

    Optional<ShoppingItem> findByIdAndHouseholdIdAndShoppingListId(
            UUID id,
            UUID householdId,
            UUID shoppingListId);

    List<ShoppingItem> findByHouseholdIdAndShoppingListIdAndPurchasedOrderByCreatedAtAsc(
            UUID householdId,
            UUID shoppingListId,
            boolean purchased);

}