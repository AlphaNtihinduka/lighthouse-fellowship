package com.lighthousefellowship.backend.service.impl;

import com.lighthousefellowship.backend.model.SermonNoteCover;
import com.lighthousefellowship.backend.repository.SermonNoteCoverRepository;
import com.lighthousefellowship.backend.service.CoverImageStorageService;
import com.lighthousefellowship.backend.service.support.CoverImage;
import com.lighthousefellowship.backend.service.support.StoredImage;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Cover images live in PostgreSQL (sermon_note_cover), one per note, so there is no
 * outside image service to set up or pay for. The public id is the note id; the URL is
 * the API path with a fresh version, so a replaced cover never shows up stale from a
 * phone's image cache. The app prefixes the path with its API address.
 */
@Service
@AllArgsConstructor
@Slf4j
public class DatabaseCoverImageStorageService implements CoverImageStorageService {

    private final SermonNoteCoverRepository sermonNoteCoverRepository;
    private final Clock clock;

    @Override
    @Transactional
    public StoredImage upload(byte[] image, UUID noteId) {
        sermonNoteCoverRepository.save(new SermonNoteCover(noteId, contentTypeOf(image), image, Instant.now(clock)));
        String version = UUID.randomUUID().toString().substring(0, 8);
        return new StoredImage("/api/notes/" + noteId + "/cover?v=" + version, noteId.toString());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CoverImage> load(String publicId) {
        UUID noteId = parse(publicId);
        if (noteId == null) {
            return Optional.empty();
        }
        return sermonNoteCoverRepository.findById(noteId)
                .map(cover -> new CoverImage(cover.getData(), cover.getContentType()));
    }

    @Override
    @Transactional
    public void delete(String publicId) {
        UUID noteId = parse(publicId);
        if (noteId == null) {
            return;
        }
        try {
            sermonNoteCoverRepository.deleteById(noteId);
        } catch (RuntimeException exception) {
            log.warn("Could not delete cover image noteId={}: {}", noteId, exception.getMessage());
        }
    }

    // The upload was already checked to be one of these (SermonNoteServiceImpl).
    private static String contentTypeOf(byte[] image) {
        if ((image[0] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if ((image[0] & 0xFF) == 0x89) {
            return "image/png";
        }
        return "image/webp";
    }

    private static UUID parse(String publicId) {
        try {
            return publicId == null ? null : UUID.fromString(publicId);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
