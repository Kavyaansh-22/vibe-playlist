-- Record whether a playlist came from the LLM or from a hand-picked fallback mix.
-- Existing rows were all LLM-made, so the default backfills them correctly.
ALTER TABLE playlist
    ADD COLUMN source text NOT NULL DEFAULT 'LLM' CHECK (source IN ('LLM', 'FALLBACK'));
