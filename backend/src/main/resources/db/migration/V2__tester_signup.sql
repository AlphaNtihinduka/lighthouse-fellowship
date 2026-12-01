-- Sign-ups for app testing (Play internal/closed testing, later TestFlight), from the
-- public form on the church website. Personal data (GDPR): only what is needed to
-- invite a tester. Deleted by an admin once testing ends (privacy policy, "Testers").

CREATE TABLE tester_signup (
    id          UUID         PRIMARY KEY,
    -- Optional: lets the admin see who is who.
    name        VARCHAR(120),
    -- The Google Play account or Apple ID email the tester installs with. Stored
    -- lowercased and trimmed by the application.
    email       VARCHAR(254) NOT NULL,
    platform    VARCHAR(10)  NOT NULL,
    -- When the tester ticked the consent box on the form.
    consent_at  TIMESTAMPTZ  NOT NULL,
    -- Set by an admin once the email is added to the tester list in the store.
    invited_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ  NOT NULL,
    -- Signing up twice with the same email and device updates the first sign-up.
    CONSTRAINT uk_tester_signup_email_platform UNIQUE (email, platform),
    CONSTRAINT ck_tester_signup_platform CHECK (platform IN ('ANDROID', 'IOS'))
);
