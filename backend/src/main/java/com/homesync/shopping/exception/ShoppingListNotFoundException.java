package com.homesync.shopping.exception;

import java.util.UUID;

public class ShoppingListNotFoundException extends RuntimeException {

    public ShoppingListNotFoundException(UUID listId) {
        super("Lista de la compra no encontrada: " + listId);
    }

}