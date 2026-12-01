package com.lighthousefellowship.backend.exception;

public class DuplicateAdminEmailException extends RuntimeException {

    public DuplicateAdminEmailException(String message) {
        super(message);
    }
}
