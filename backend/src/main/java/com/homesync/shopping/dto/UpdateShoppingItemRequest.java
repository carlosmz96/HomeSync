package com.homesync.shopping.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateShoppingItemRequest(

        @NotBlank(message = "El nombre del producto es obligatorio.")
        @Size(max = 200, message = "El nombre no puede superar los 200 caracteres.")
        String name,

        @DecimalMin(value = "0.01", message = "La cantidad debe ser mayor que cero.")
        @Digits(integer = 8, fraction = 2, message = "La cantidad admite hasta 8 enteros y 2 decimales.")
        BigDecimal quantity,

        @Size(max = 30, message = "La unidad no puede superar los 30 caracteres.")
        String unit,

        @Size(max = 60, message = "La categoría no puede superar los 60 caracteres.")
        String category,

        @Size(max = 5000, message = "La nota no puede superar los 5000 caracteres.")
        String note

) {
}