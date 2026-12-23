package com.homesync.shopping.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.homesync.shopping.entity.ShoppingList;
import com.homesync.shopping.entity.ShoppingListStatus;

public interface ShoppingListRepository extends JpaRepository<ShoppingList, UUID> {

    List<ShoppingList> findByHouseholdIdAndStatusOrderByCreatedAtDesc(
            UUID householdId,
            ShoppingListStatus status);

    Optional<ShoppingList> findByIdAndHouseholdId(
            UUID id,
            UUID householdId);

}