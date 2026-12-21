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

  // Conservative lexical fallback: only return a row when the full normalized
  // question is contained in the stored question or vice versa.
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
