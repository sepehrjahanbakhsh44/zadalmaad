-- Kihaan human review staging and immutable decision history.
-- This migration is intentionally not applied to production until the reviewer
-- workflow and authenticated access layer have been reviewed and tested.

CREATE TABLE IF NOT EXISTS kihaan_content_reviews (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  batch_id TEXT NOT NULL,
  item_id INTEGER NOT NULL,
  category TEXT NOT NULL,
  question TEXT NOT NULL,
  question_norm TEXT NOT NULL,
  proposed_answer TEXT NOT NULL,
  sources_json TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'pending'
    CHECK (status IN ('pending', 'needs_revision', 'approved', 'rejected')),
  reviewer TEXT,
  reviewed_at TEXT,
  review_notes TEXT,
  verified_sources_json TEXT,
  created_at TEXT NOT NULL DEFAULT (datetime('now')),
  updated_at TEXT NOT NULL DEFAULT (datetime('now')),
  UNIQUE(batch_id, item_id)
);

CREATE INDEX IF NOT EXISTS idx_kihaan_content_reviews_status
  ON kihaan_content_reviews(status, created_at);
CREATE INDEX IF NOT EXISTS idx_kihaan_content_reviews_question
  ON kihaan_content_reviews(question_norm);

CREATE TABLE IF NOT EXISTS kihaan_review_events (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  review_id INTEGER NOT NULL,
  event_type TEXT NOT NULL
    CHECK (event_type IN ('submitted', 'needs_revision', 'approved', 'rejected', 'edited')),
  reviewer TEXT,
  note TEXT,
  created_at TEXT NOT NULL DEFAULT (datetime('now')),
  FOREIGN KEY (review_id) REFERENCES kihaan_content_reviews(id)
    ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_kihaan_review_events_review
  ON kihaan_review_events(review_id, created_at);
