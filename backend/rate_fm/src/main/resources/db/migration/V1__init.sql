-- ---------------------------------------------------------------------------
-- Users & identities
-- For now users sign in with email+password. Other providers can be added
-- later as new rows in user_identities (one row per login method).
-- ---------------------------------------------------------------------------
CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username      VARCHAR(30)  NOT NULL,
    display_name  VARCHAR(100) NOT NULL,
    email         VARCHAR(320),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_users_username ON users (lower(username));
CREATE UNIQUE INDEX ux_users_email    ON users (lower(email));

CREATE TABLE user_identities (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id           BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    provider          VARCHAR(20)  NOT NULL CHECK (provider IN ('EMAIL')),
    -- EMAIL: the lowercased email address
    provider_subject  VARCHAR(320) NOT NULL,
    password_hash     VARCHAR(100),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_identity_subject  UNIQUE (provider, provider_subject),
    CONSTRAINT ux_identity_per_user UNIQUE (user_id, provider),
    CONSTRAINT ck_email_has_password CHECK (provider <> 'EMAIL' OR password_hash IS NOT NULL)
);

-- ---------------------------------------------------------------------------
-- Catalog (imported lazily from MusicBrainz)
-- An "album" is a MusicBrainz release group. Its tracklist comes from one
-- canonical release inside that group (the earliest official one).
-- ---------------------------------------------------------------------------
CREATE TABLE albums (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    release_group_mbid  UUID         NOT NULL UNIQUE,
    release_mbid        UUID         NOT NULL,
    title               VARCHAR(500) NOT NULL,
    artist_credit       VARCHAR(500) NOT NULL,
    primary_type        VARCHAR(50),
    -- MusicBrainz dates can be partial ("1997" or "1997-05"), so keep as text
    release_date        VARCHAR(10),
    imported_at         TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE tracks (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    album_id        BIGINT       NOT NULL REFERENCES albums (id) ON DELETE CASCADE,
    recording_mbid  UUID,
    disc_number     INT          NOT NULL,
    position        INT          NOT NULL,
    title           VARCHAR(500) NOT NULL,
    length_ms       INT,
    CONSTRAINT ux_track_position UNIQUE (album_id, disc_number, position)
);

-- ---------------------------------------------------------------------------
-- Ratings: one score per user per track, 1..10 (shown as half-stars 0.5..5)
-- ---------------------------------------------------------------------------
CREATE TABLE track_ratings (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    track_id    BIGINT      NOT NULL REFERENCES tracks (id) ON DELETE CASCADE,
    score       SMALLINT    NOT NULL CHECK (score BETWEEN 1 AND 10),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_rating_user_track UNIQUE (user_id, track_id)
);
CREATE INDEX ix_track_ratings_track ON track_ratings (track_id);
