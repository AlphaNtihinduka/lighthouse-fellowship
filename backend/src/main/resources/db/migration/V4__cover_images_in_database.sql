-- Cover images are stored in PostgreSQL instead of Cloudinary (decided 2026-12-01).
-- One row per note, in its own table so note reads never load the image bytes. The
-- app downloads it from GET /api/notes/{id}/cover (published notes only).

CREATE TABLE sermon_note_cover (
    note_id       UUID         PRIMARY KEY REFERENCES sermon_note (id) ON DELETE CASCADE,
    content_type  VARCHAR(20)  NOT NULL,
    -- Shrunk by the dashboard before upload; the backend caps it at 2 MB.
    data          BYTEA        NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_sermon_note_cover_content_type
        CHECK (content_type IN ('image/jpeg', 'image/png', 'image/webp'))
);

-- Covers from the Cloudinary days (none were ever uploaded: Cloudinary was not set up)
-- would point at a service that is gone.
UPDATE sermon_note SET cover_image_url = NULL, cover_image_public_id = NULL
WHERE cover_image_url IS NOT NULL;
