-- Gemini results by mood, so the same mood doesn't cost a second LLM call.
-- Looked up only by primary key, so the jsonb column needs no index of its own.
-- mood is the normalized text behind the hash, kept so a human can read the table.
CREATE TABLE playlist_cache (
    mood_hash  text        PRIMARY KEY,
    mood       text        NOT NULL,
    playlist   jsonb       NOT NULL,
    created_at timestamptz NOT NULL
);
