import { normalizePersianQuestion } from "./kihaan-knowledge.js";

const ALLOWED_REVIEW_STATUSES = new Set(["pending", "needs_revision", "approved", "rejected"]);

function isNonEmptyString(value) {
  return typeof value === "string" && value.trim().length > 0;
}

function isVerifiedHttpsReference(reference) {
  if (!reference || !isNonEmptyString(reference.title) || !isNonEmptyString(reference.url)) {
    return false;
  }
  try {
    const url = new URL(reference.url);
    return url.protocol === "https:" && Boolean(url.hostname) &&
      !url.username && !url.password;
  } catch {
    return false;
  }
}

/**
 * Validate a reviewed seed item before it can be converted into a published
 * knowledge record. This is deliberately a pure gate: it does not write to D1.
 */
export function validateApprovedReviewItem(item) {
  const errors = [];

  if (!item || typeof item !== "object" || Array.isArray(item)) {
    return { ok: false, errors: ["item must be an object"], record: null };
  }

  const review = item.review;
  if (!review || typeof review !== "object" || Array.isArray(review)) {
    return { ok: false, errors: ["review metadata is required"], record: null };
  }

  if (!ALLOWED_REVIEW_STATUSES.has(review.status)) {
    errors.push("review.status is invalid");
  } else if (review.status !== "approved") {
    errors.push("only approved items can be published");
  }

  if (!isNonEmptyString(item.category)) errors.push("category is required");
  if (!isNonEmptyString(item.question)) errors.push("question is required");
  if (!isNonEmptyString(item.proposed_answer)) errors.push("proposed_answer is required");

  const normalized = normalizePersianQuestion(item.question);
  if (!normalized) errors.push("question must not be empty after normalization");

  if (!isNonEmptyString(review.reviewer)) errors.push("reviewer is required");
  if (!isNonEmptyString(review.reviewed_at) ||
      !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,3})?Z$/.test(review.reviewed_at) ||
      Number.isNaN(Date.parse(review.reviewed_at))) {
    errors.push("reviewed_at must be a valid UTC ISO-8601 timestamp");
  }

  const verified = review.verified_references;
  if (!Array.isArray(verified) || verified.length === 0) {
    errors.push("at least one verified reference is required");
  } else if (!verified.every(isVerifiedHttpsReference)) {
    errors.push("every verified reference must have a title and a safe HTTPS URL");
  }

  if (errors.length) return { ok: false, errors, record: null };

  const primarySource = verified[0];
  return {
    ok: true,
    errors: [],
    record: {
      category: item.category.trim(),
      question: item.question.trim(),
      question_norm: normalized,
      answer: item.proposed_answer.trim(),
      source_title: primarySource.title.trim(),
      source_url: primarySource.url.trim(),
      source_note: "Human-reviewed; reviewer: " + review.reviewer.trim(),
      status: "published"
    }
  };
}
