package com.lighthousefellowship.backend.exception;

public class AdminUserNotFoundException extends RuntimeException {

    public AdminUserNotFoundException(String message) {
        super(message);
    }
}
