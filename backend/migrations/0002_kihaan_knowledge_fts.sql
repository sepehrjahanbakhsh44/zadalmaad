-- Full-text index for Persian religious question retrieval.
CREATE VIRTUAL TABLE IF NOT EXISTS kihaan_knowledge_fts USING fts5(
  question_norm,
  content='kihaan_knowledge',
  content_rowid='id',
  tokenize='unicode61 remove_diacritics 2'
);

CREATE TRIGGER IF NOT EXISTS kihaan_knowledge_ai AFTER INSERT ON kihaan_knowledge BEGIN
  INSERT INTO kihaan_knowledge_fts(rowid, question_norm) VALUES (new.id, new.question_norm);
END;

CREATE TRIGGER IF NOT EXISTS kihaan_knowledge_ad AFTER DELETE ON kihaan_knowledge BEGIN
  INSERT INTO kihaan_knowledge_fts(kihaan_knowledge_fts, rowid, question_norm)
  VALUES ('delete', old.id, old.question_norm);
END;

CREATE TRIGGER IF NOT EXISTS kihaan_knowledge_au AFTER UPDATE OF question_norm ON kihaan_knowledge BEGIN
  INSERT INTO kihaan_knowledge_fts(kihaan_knowledge_fts, rowid, question_norm)
  VALUES ('delete', old.id, old.question_norm);
  INSERT INTO kihaan_knowledge_fts(rowid, question_norm) VALUES (new.id, new.question_norm);
END;

INSERT INTO kihaan_knowledge_fts(kihaan_knowledge_fts) VALUES ('rebuild');
