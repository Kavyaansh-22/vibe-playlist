-- People who logged in with Spotify. Their Spotify tokens are never stored here: they stay in the login session.
CREATE TABLE app_user (
    id                 bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    spotify_account_id text        NOT NULL UNIQUE,
    display_name       text,
    created_at         timestamptz NOT NULL,
    last_login_at      timestamptz NOT NULL
);

-- Which browsers (guest cookies) belong to which person, so their playlists follow them across devices.
-- One person per browser: logging in as someone else moves it.
CREATE TABLE guest_account (
    guest_id text   PRIMARY KEY,
    user_id  bigint NOT NULL REFERENCES app_user (id) ON DELETE CASCADE
);

CREATE INDEX guest_account_user_id_idx ON guest_account (user_id);

-- Who made each playlist. Playlists from before this migration have no owner.
ALTER TABLE playlist ADD COLUMN guest_id text;

CREATE INDEX playlist_guest_id_idx ON playlist (guest_id, created_at DESC);
