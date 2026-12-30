package com.campus.lostandfound.exception;

/**
 * Thrown when a logged-in user requests an action that their role does not allow.
 */
public class UnauthorizedActionException extends RuntimeException {

    public UnauthorizedActionException(String message) {
        super(message);
    }
}
