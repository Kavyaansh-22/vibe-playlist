-- One row per guest per day: how many AI playlists they've used.
-- The primary key (guest_id, day) is what makes the atomic upsert in QuotaService work:
-- concurrent requests for the same guest and day hit the same row and take turns.
-- Old rows are harmless (a few bytes each); clean them up with a scheduled job if it ever matters.
CREATE TABLE daily_quota (
    guest_id text NOT NULL,
    day      date NOT NULL,
    used     int  NOT NULL CHECK (used >= 0),
    PRIMARY KEY (guest_id, day)
);
