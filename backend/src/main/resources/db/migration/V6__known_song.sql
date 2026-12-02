-- Songs the catalogue has confirmed exist, so popular ones are only looked up once.
-- song_key is the normalized "title|artist"; a song that exists keeps existing, so rows never expire.
CREATE TABLE known_song (
    song_key   text        PRIMARY KEY,
    checked_at timestamptz NOT NULL DEFAULT now()
);
