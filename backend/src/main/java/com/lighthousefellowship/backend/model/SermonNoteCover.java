package com.lighthousefellowship.backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.Instant;
import java.util.UUID;

// A note's cover image (V4__cover_images_in_database.sql). Separate from SermonNote so
// loading a note never loads the image.
@Entity
@Table(name = "sermon_note_cover")
@AllArgsConstructor
@NoArgsConstructor
@Data
public class SermonNoteCover {

    @Id
    private UUID noteId;

    @Column(nullable = false, length = 20)
    private String contentType;

    @ToString.Exclude
    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] data;

    @Column(nullable = false)
    private Instant updatedAt;
}
