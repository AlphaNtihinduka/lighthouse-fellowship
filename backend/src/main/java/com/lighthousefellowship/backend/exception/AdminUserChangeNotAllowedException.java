package com.lighthousefellowship.backend.exception;

public class AdminUserChangeNotAllowedException extends RuntimeException {

    public AdminUserChangeNotAllowedException(String message) {
        super(message);
    }
}
