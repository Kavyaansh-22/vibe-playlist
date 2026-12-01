-- A generated playlist. id is internal; slug is the public share-link ID.
CREATE TABLE playlist (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    slug        text        NOT NULL UNIQUE,
    mood        text        NOT NULL CHECK (char_length(mood) BETWEEN 1 AND 200),
    name        text        NOT NULL,
    description text        NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now()
);

-- Songs in a playlist, in order. One row per song (rather than a JSON blob) so
-- later we can query across playlists, e.g. "most recommended songs".
-- The primary key starts with playlist_id, so it also serves as the foreign-key index.
CREATE TABLE playlist_track (
    playlist_id bigint NOT NULL REFERENCES playlist (id) ON DELETE CASCADE,
    position    int    NOT NULL CHECK (position >= 0),
    title       text   NOT NULL,
    artist      text   NOT NULL,
    PRIMARY KEY (playlist_id, position)
);
