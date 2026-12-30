package com.campus.lostandfound.exception;

/**
 * Thrown when an ownership claim or status transition violates business rules.
 */
public class InvalidClaimException extends RuntimeException {

    public InvalidClaimException(String message) {
        super(message);
    }
}
