package com.campus.lostandfound.exception;

/**
 * Thrown when item, user, or claim input fails domain validation.
 */
public class InvalidItemDataException extends RuntimeException {

    public InvalidItemDataException(String message) {
        super(message);
    }
}
