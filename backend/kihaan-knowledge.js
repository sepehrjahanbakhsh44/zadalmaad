const MAX_QUESTION_LENGTH = 1200;

export function normalizePersianQuestion(value) {
  return String(value || "")
    .normalize("NFKC")
    .replace(/[\u064A\u0649]/g, "ی")
    .replace(/\u0643/g, "ک")
    .replace(/[\u064B-\u065F\u0670\u0640]/g, "")
    .replace(/[؟?!.,،؛:()\[\]{}"'«»]/g, " ")
    .replace(/\s+/g, " ")
    .trim()
    .toLowerCase()
    .slice(0, MAX_QUESTION_LENGTH);
}

export async function findPublishedAnswer(db, question) {
  const normalized = normalizePersianQuestion(question);
  if (!normalized) return null;

  const exact = await db.prepare(
    "SELECT id, category, question, answer, source_title, source_url, source_note FROM kihaan_knowledge WHERE status = 'published' AND question_norm = ? LIMIT 1"
  ).bind(normalized).first();
  if (exact) return { ...exact, match: "exact" };

  // FTS5 token search tolerates word-order changes and additional phrasing.
  // Tokens are quoted before building the MATCH expression to prevent FTS syntax injection.
  const tokens = normalized.split(" ").filter(Boolean).slice(0, 20);
  if (tokens.length) {
    const matchExpression = tokens.map(token => '"' + token.replace(/"/g, '""') + '"').join(" AND ");
    try {
      const semantic = await db.prepare(
        "SELECT k.id, k.category, k.question, k.answer, k.source_title, k.source_url, k.source_note FROM kihaan_knowledge_fts f JOIN kihaan_knowledge k ON k.id = f.rowid WHERE kihaan_knowledge_fts MATCH ? AND k.status = 'published' ORDER BY bm25(kihaan_knowledge_fts) LIMIT 1"
      ).bind(matchExpression).first();
      if (semantic) return { ...semantic, match: "full_text" };
    } catch {
      // Continue to the conservative fallback if a token cannot be indexed.
    }
  }

  // Conservative fallback for short or unusual questions.
  const similar = await db.prepare(
    "SELECT id, category, question, answer, source_title, source_url, source_note FROM kihaan_knowledge WHERE status = 'published' AND (instr(question_norm, ?) > 0 OR instr(?, question_norm) > 0) ORDER BY length(question_norm) ASC LIMIT 1"
  ).bind(normalized, normalized).first();
  return similar ? { ...similar, match: "phrase" } : null;
}

export async function queueUnansweredQuestion(db, question) {
  const normalized = normalizePersianQuestion(question);
  if (!normalized) return;
  await db.prepare(
    "INSERT OR IGNORE INTO kihaan_research_queue (question, question_norm, status) VALUES (?, ?, 'pending')"
  ).bind(String(question).trim().slice(0, MAX_QUESTION_LENGTH), normalized).run();
}

export function formatKnowledgeReply(row) {
  const source = row.source_title
    ? "\n\nمنبع: " + row.source_title + (row.source_url ? " — " + row.source_url : "")
    : "";
  return row.answer + source;
}
