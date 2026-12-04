-- Phone or computer, for the site-wide "playlists made" numbers. Not personal data: just the browser type.
-- Playlists made before this column existed stay NULL (not known).
ALTER TABLE playlist
    ADD COLUMN device text CHECK (device IN ('MOBILE', 'DESKTOP', 'UNKNOWN'));
