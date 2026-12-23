package com.homesync.shopping.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateShoppingListRequest(
        @NotBlank
        @Size(max = 120)
        String name) {
}