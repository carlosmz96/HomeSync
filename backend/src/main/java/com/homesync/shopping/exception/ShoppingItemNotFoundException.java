package com.homesync.shopping.exception;

import java.util.UUID;

public class ShoppingItemNotFoundException extends RuntimeException {

    public ShoppingItemNotFoundException(UUID itemId) {
        super("Producto de compra no encontrado: " + itemId);
    }

}