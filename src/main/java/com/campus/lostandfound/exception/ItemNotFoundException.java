package com.campus.lostandfound.exception;

/**
 * Thrown when a requested item cannot be located in the system.
 */
public class ItemNotFoundException extends RuntimeException {

    public ItemNotFoundException(String itemId) {
        super("Item not found with ID: " + itemId);
    }
}
