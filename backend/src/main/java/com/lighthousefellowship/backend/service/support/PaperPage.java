package com.lighthousefellowship.backend.service.support;

// One uploaded page of a sermon sheet: a photo or a PDF, already checked by its magic bytes.
public record PaperPage(byte[] bytes, Kind kind) {

    public enum Kind {
        JPEG,
        PNG,
        WEBP,
        PDF
    }
}
