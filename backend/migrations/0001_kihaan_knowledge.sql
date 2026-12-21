-- Kihaan knowledge engine: reviewed, source-attributed answers only.
CREATE TABLE IF NOT EXISTS kihaan_knowledge (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  category TEXT NOT NULL,
  question TEXT NOT NULL,
  question_norm TEXT NOT NULL UNIQUE,
  answer TEXT NOT NULL,
  source_title TEXT NOT NULL,
  source_url TEXT NOT NULL,
  source_note TEXT,
  reviewer TEXT NOT NULL,
  reviewed_at TEXT NOT NULL DEFAULT (datetime('now')),
  status TEXT NOT NULL DEFAULT 'published' CHECK (status IN ('published','archived'))
);
CREATE INDEX IF NOT EXISTS idx_kihaan_knowledge_category ON kihaan_knowledge(category);
CREATE INDEX IF NOT EXISTS idx_kihaan_knowledge_status ON kihaan_knowledge(status);

CREATE TABLE IF NOT EXISTS kihaan_research_queue (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  question TEXT NOT NULL,
  question_norm TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending','researching','awaiting_review','approved','rejected')),
  proposed_answer TEXT,
  sources_json TEXT,
  created_at TEXT NOT NULL DEFAULT (datetime('now')),
  updated_at TEXT NOT NULL DEFAULT (datetime('now')),
  UNIQUE(question_norm, status)
);
CREATE INDEX IF NOT EXISTS idx_kihaan_research_status ON kihaan_research_queue(status, created_at);
