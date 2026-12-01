package com.lighthousefellowship.backend.exception;

public class NoteImportFailedException extends RuntimeException {

    public NoteImportFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
