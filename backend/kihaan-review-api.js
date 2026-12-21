import { normalizePersianQuestion } from "./kihaan-knowledge.js";
import { validateApprovedReviewItem } from "./kihaan-review-import.js";

const JSON_HEADERS = {
  "content-type": "application/json; charset=utf-8",
  "cache-control": "no-store",
  "x-content-type-options": "nosniff"
};

function response(data, status = 200) {
  return new Response(JSON.stringify(data), { status, headers: JSON_HEADERS });
}

function reviewerAllowlist(env) {
  return new Set(String(env.KIHAAN_REVIEWER_EMAILS || "")
    .split(",").map(value => value.trim().toLowerCase()).filter(Boolean));
}

async function getAuthorizedReviewer(ctx, env) {
  if (!ctx?.access || typeof ctx.access.getIdentity !== "function") return null;
  const identity = await ctx.access.getIdentity();
  const email = typeof identity?.email === "string" ? identity.email.trim().toLowerCase() : "";
  if (!email || !reviewerAllowlist(env).has(email)) return null;
  return email;
}

function originAllowed(request, env) {
  const origin = request.headers.get("origin");
  if (!origin) return false;
  const allowed = String(env.KIHAAN_REVIEW_ORIGINS || "")
    .split(",").map(value => value.trim()).filter(Boolean);
  return allowed.includes(origin);
}

function validVerifiedSources(value) {
  return Array.isArray(value) && value.length > 0 && value.length <= 12 &&
    value.every(source => {
      if (!source || typeof source.title !== "string" || !source.title.trim() ||
          typeof source.url !== "string" || !source.url.trim()) return false;
      try {
        const url = new URL(source.url);
        return url.protocol === "https:" && !url.username && !url.password;
      } catch { return false; }
    });
}

export async function handleKihaanReviewRequest(request, env, ctx) {
  const url = new URL(request.url);
  if (!url.pathname.startsWith("/admin/reviews")) return null;

  if (request.method !== "GET" && request.method !== "POST") {
    return response({ error: "Method not allowed" }, 405);
  }
  if (!env.KIHAAN_DB) return response({ error: "Review database is not configured." }, 503);
  if (!env.KIHAAN_REVIEWER_EMAILS || !env.KIHAAN_REVIEW_ORIGINS) {
    return response({ error: "Reviewer access is not configured." }, 503);
  }

  if (!ctx?.access || typeof ctx.access.getIdentity !== "function") {
    return response({ error: "Cloudflare Access authentication is required." }, 401);
  }

  let reviewer;
  try {
    reviewer = await getAuthorizedReviewer(ctx, env);
  } catch {
    return response({ error: "Authentication could not be verified." }, 401);
  }
  if (!reviewer) return response({ error: "Access denied." }, 403);

  if (request.method === "POST" && !originAllowed(request, env)) {
    return response({ error: "Origin is not allowed." }, 403);
  }

  const db = env.KIHAAN_DB;
  const collection = url.pathname === "/admin/reviews";

  if (request.method === "GET" && collection) {
    const status = url.searchParams.get("status") || "pending";
    if (!["pending", "needs_revision", "approved", "rejected"].includes(status)) {
      return response({ error: "Invalid review status." }, 400);
    }
    const limit = Math.min(100, Math.max(1, Number.parseInt(url.searchParams.get("limit") || "30", 10) || 30));
    const rows = await db.prepare(
      "SELECT id, batch_id, item_id, category, question, proposed_answer, sources_json, status, reviewer, reviewed_at, review_notes, verified_sources_json, created_at, updated_at FROM kihaan_content_reviews WHERE status = ? ORDER BY created_at ASC LIMIT ?"
    ).bind(status, limit).all();
    return response({ items: rows.results || [] });
  }

  const match = url.pathname.match(/^\/admin\/reviews\/(\d+)(?:\/decision)?$/);
  if (!match) return response({ error: "Not found." }, 404);
  const reviewId = Number(match[1]);
  if (!Number.isSafeInteger(reviewId) || reviewId < 1) return response({ error: "Invalid review ID." }, 400);
  const decisionRoute = url.pathname.endsWith("/decision");

  if (request.method === "GET" && !decisionRoute) {
    const row = await db.prepare(
      "SELECT id, batch_id, item_id, category, question, proposed_answer, sources_json, status, reviewer, reviewed_at, review_notes, verified_sources_json, created_at, updated_at FROM kihaan_content_reviews WHERE id = ? LIMIT 1"
    ).bind(reviewId).first();
    return row ? response({ item: row }) : response({ error: "Review item not found." }, 404);
  }

  if (request.method !== "POST" || !decisionRoute) return response({ error: "Not found." }, 404);

  let body;
  try {
    const raw = await request.text();
    if (raw.length > 16000) return response({ error: "Request is too large." }, 413);
    body = JSON.parse(raw);
  } catch {
    return response({ error: "Invalid JSON body." }, 400);
  }

  const status = body?.status;
  const note = typeof body?.note === "string" ? body.note.trim().slice(0, 4000) : "";
  if (!["approved", "needs_revision", "rejected"].includes(status)) {
    return response({ error: "Decision must be approved, needs_revision, or rejected." }, 400);
  }
  if (status !== "approved" && !note) {
    return response({ error: "A review note is required for this decision." }, 400);
  }

  let verifiedSources = [];
  if (status === "approved") {
    if (!validVerifiedSources(body.verified_sources)) {
      return response({ error: "Approval requires at least one verified HTTPS source." }, 400);
    }
    verifiedSources = body.verified_sources;
  }

  const existing = await db.prepare(
    "SELECT id, batch_id, item_id, category, question, proposed_answer, status FROM kihaan_content_reviews WHERE id = ? LIMIT 1"
  ).bind(reviewId).first();
  if (!existing) return response({ error: "Review item not found." }, 404);
  if (!["pending", "needs_revision"].includes(existing.status)) {
    return response({ error: "This review item is already finalized." }, 409);
  }

  const reviewedAt = new Date().toISOString();
  if (status === "approved") {
    const validation = validateApprovedReviewItem({
      category: existing.category,
      question: existing.question,
      proposed_answer: existing.proposed_answer,
      review: {
        status,
        reviewer,
        reviewed_at: reviewedAt,
        verified_references: verifiedSources
      }
    });
    if (!validation.ok) return response({ error: "Approval validation failed.", details: validation.errors }, 400);

    const duplicate = await db.prepare(
      "SELECT id FROM kihaan_knowledge WHERE question_norm = ? LIMIT 1"
    ).bind(normalizePersianQuestion(existing.question)).first();
    if (duplicate) return response({ error: "A knowledge entry already exists for this normalized question." }, 409);
  }

  const verifiedJson = status === "approved" ? JSON.stringify(verifiedSources) : null;
  try {
    const results = await db.batch([
      db.prepare(
        "UPDATE kihaan_content_reviews SET status = ?, reviewer = ?, reviewed_at = ?, review_notes = ?, verified_sources_json = ?, updated_at = datetime('now') WHERE id = ? AND status IN ('pending', 'needs_revision')"
      ).bind(status, reviewer, reviewedAt, note || null, verifiedJson, reviewId),
      db.prepare(
        "INSERT INTO kihaan_review_events (review_id, event_type, reviewer, note) SELECT ?, ?, ?, ? WHERE changes() > 0"
      ).bind(reviewId, status, reviewer, note || "Verified sources checked and approved."),
      db.prepare(
        "INSERT INTO kihaan_knowledge (category, question, question_norm, answer, source_title, source_url, source_note, reviewer, reviewed_at, status) SELECT category, question, question_norm, proposed_answer, json_extract(verified_sources_json, '$[0].title'), json_extract(verified_sources_json, '$[0].url'), 'Human-reviewed', reviewer, reviewed_at, 'published' FROM kihaan_content_reviews WHERE id = ? AND status = 'approved' AND ? = 'approved' AND NOT EXISTS (SELECT 1 FROM kihaan_knowledge WHERE question_norm = kihaan_content_reviews.question_norm)"
      ).bind(reviewId, status)
    ]);
    if (!results?.[0]?.meta?.changes) return response({ error: "Review item changed concurrently; reload it." }, 409);
    return response({ ok: true, id: reviewId, status, reviewer, reviewed_at: reviewedAt });
  } catch (error) {
    console.error("Kihaan review decision failed", {
      errorName: error instanceof Error ? error.name : "UnknownError"
    });
    return response({ error: "Could not save the review decision." }, 503);
  }
}
