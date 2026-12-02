-- A Group Vibe room. Friends join with the short code; the host locks it and generates one blended playlist.
CREATE TABLE room (
    id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code             text        NOT NULL UNIQUE,
    host_guest_id    text        NOT NULL,
    languages        text        NOT NULL, -- e.g. 'HINDI,ENGLISH'; empty means any
    status           text        NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'GENERATING', 'DONE')),
    generations      int         NOT NULL DEFAULT 0,
    generating_since timestamptz,          -- set only while GENERATING; also identifies that attempt
    playlist_slug    text REFERENCES playlist (slug), -- not indexed: playlists are never deleted
    created_at       timestamptz NOT NULL,
    expires_at       timestamptz NOT NULL
);

CREATE INDEX room_expires_at_idx ON room (expires_at); -- for the cleanup job

-- One mood per guest per room. The primary key starts with room_id, so it also serves as the foreign-key index.
CREATE TABLE room_member (
    room_id   bigint      NOT NULL REFERENCES room (id) ON DELETE CASCADE,
    guest_id  text        NOT NULL,
    name      text        NOT NULL CHECK (char_length(name) BETWEEN 1 AND 20),
    mood      text        NOT NULL CHECK (char_length(mood) BETWEEN 1 AND 200),
    joined_at timestamptz NOT NULL,
    PRIMARY KEY (room_id, guest_id)
);
