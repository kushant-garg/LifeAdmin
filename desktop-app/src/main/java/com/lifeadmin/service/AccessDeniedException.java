package com.lifeadmin.service;

/**
 * Thrown when the logged-in user tries something their role does not allow,
 * or touches data that is not theirs. The message is safe to show the user.
 */
public class AccessDeniedException extends RuntimeException {

    public AccessDeniedException(String message) {
        super(message);
    }
}
