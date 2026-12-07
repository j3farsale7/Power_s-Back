-- Anonymous outage records sent by the PowersBack app.
CREATE TABLE IF NOT EXISTS outages (
  id           INTEGER PRIMARY KEY AUTOINCREMENT,
  start_utc    TEXT    NOT NULL,                 -- e.g. 2026-11-24T10:00:00Z
  duration_sec INTEGER NOT NULL,
  city         TEXT    NOT NULL DEFAULT 'unknown',
  received_at  TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
  UNIQUE (start_utc, duration_sec, city)        -- drops exact duplicates from resent batches
);

CREATE INDEX IF NOT EXISTS outages_start ON outages (start_utc);
