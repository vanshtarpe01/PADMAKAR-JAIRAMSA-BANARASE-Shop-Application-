package com.bajimandi.pjb.exception;

/**
 * Base unchecked exception for all application-specific errors within
 * the Bajimandi Management System.
 */
public class AppException extends RuntimeException {

    public AppException(String message) {
        super(message);
    }

    public AppException(String message, Throwable cause) {
        super(message, cause);
    }
}

