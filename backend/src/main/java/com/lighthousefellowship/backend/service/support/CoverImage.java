package com.lighthousefellowship.backend.service.support;

// A cover image as served to the app and the dashboard.
public record CoverImage(byte[] data, String contentType) {
}
