import test from "node:test";
import assert from "node:assert/strict";
import {
  normalizePersianQuestion,
  findPublishedAnswer,
  queueUnansweredQuestion
} from "./kihaan-knowledge.js";

function createDb(firstResults = []) {
  const calls = [];
  return {
    calls,
    prepare(sql) {
      const call = { sql, values: [] };
      calls.push(call);
      return {
        bind(...values) {
          call.values = values;
          return this;
        },
        async first() {
          return firstResults.shift() ?? null;
        },
        async run() {
          return { success: true };
        }
      };
    }
  };
}

test("normalizes Arabic/Persian letter variants, diacritics and spacing", () => {
  assert.equal(
    normalizePersianQuestion("  كَيْفَ   تُصَلِّي؟ "),
    "کیف تصلی"
  );
  assert.equal(normalizePersianQuestion("يَكْتُبُ"), "یکتب");
});

test("returns null for an empty normalized question without querying D1", async () => {
  const db = createDb();
  assert.equal(await findPublishedAnswer(db, " ؟  "), null);
  assert.equal(db.calls.length, 0);
});

test("returns a published exact match", async () => {
  const row = {
    id: 7,
    category: "quran",
    question: "نماز صبح چند رکعت است؟",
    answer: "دو رکعت است.",
    source_title: "نمونه منبع",
    source_url: null,
    source_note: null
  };
  const db = createDb([row]);
  const result = await findPublishedAnswer(db, "نماز صبح چند رکعت است؟");
  assert.deepEqual(result, { ...row, match: "exact" });
  assert.match(db.calls[0].sql, /status = 'published'/);
  assert.deepEqual(db.calls[0].values, ["نماز صبح چند رکعت است"]);
});

test("returns null when exact, FTS and phrase lookups miss", async () => {
  const db = createDb([null, null, null]);
  assert.equal(await findPublishedAnswer(db, "پرسش ناشناخته"), null);
  assert.equal(db.calls.length, 3);
  assert.match(db.calls[1].sql, /MATCH/);
});

test("queues a normalized question and preserves the original display text", async () => {
  const db = createDb();
  await queueUnansweredQuestion(db, "  كیف نماز؟  ");
  assert.equal(db.calls.length, 1);
  assert.match(db.calls[0].sql, /INSERT OR IGNORE/);
  assert.deepEqual(db.calls[0].values, ["كیف نماز؟", "کیف نماز"]);
});

test("does not queue an empty question", async () => {
  const db = createDb();
  await queueUnansweredQuestion(db, "   ؟ ");
  assert.equal(db.calls.length, 0);
});

test("initial review corpus contains 100 sourced, unpublished candidates", async () => {
  const { readFile } = await import("node:fs/promises");
  const { fileURLToPath } = await import("node:url");
  const path = fileURLToPath(new URL("./seeds/kihaan-initial-100-review.json", import.meta.url));
  const corpus = JSON.parse(await readFile(path, "utf8"));
  assert.equal(corpus.items.length, 100);
  assert.equal(corpus.status, "awaiting_human_review");
  assert.equal(corpus.review_workflow.policy, "human_approval_required");
  const ids = corpus.items.map(item => item.id);
  assert.equal(new Set(ids).size, 100, "candidate IDs must be unique");
  assert.ok(corpus.items.every(item =>
    item.question && item.proposed_answer && item.references?.length &&
    item.review?.status === "pending" &&
    item.review.reviewer === null &&
    item.review.reviewed_at === null &&
    item.review.verified_references.length === 0 &&
    item.references.every(source => {
      const url = new URL(source.url);
      return source.title && url.protocol === "https:" && url.hostname === "quran.com";
    })
  ), "every candidate must have a valid Quran.com source URL and remain pending");
});

import { validateApprovedReviewItem } from "./kihaan-review-import.js";

function approvedFixture(overrides = {}) {
  return {
    id: 9001,
    category: "قرآن",
    question: "قرآن چیست؟",
    proposed_answer: "قرآن کتاب هدایت است.",
    references: [{ title: "Quran 2:2", url: "https://quran.com/2/2" }],
    review: {
      status: "approved",
      reviewer: "qualified-reviewer",
      reviewed_at: "2026-12-21T10:00:00Z",
      notes: "Reviewed",
      verified_references: [{ title: "Quran 2:2", url: "https://quran.com/2/2" }]
    },
    ...overrides
  };
}

test("publication gate rejects pending, needs_revision and rejected candidates", () => {
  for (const status of ["pending", "needs_revision", "rejected"]) {
    const result = validateApprovedReviewItem(approvedFixture({
      review: { ...approvedFixture().review, status }
    }));
    assert.equal(result.ok, false);
    assert.equal(result.record, null);
    assert.ok(result.errors.some(error => error.includes("only approved")));
  }
});

test("publication gate accepts a fully reviewed item and creates a published record", () => {
  const result = validateApprovedReviewItem(approvedFixture());
  assert.equal(result.ok, true);
  assert.deepEqual(result.errors, []);
  assert.equal(result.record.status, "published");
  assert.equal(result.record.question_norm, "قرآن چیست");
  assert.equal(result.record.source_url, "https://quran.com/2/2");
});

test("publication gate rejects missing reviewer, timestamp or verified references", () => {
  const fixture = approvedFixture();
  fixture.review.reviewer = " ";
  fixture.review.reviewed_at = "yesterday";
  fixture.review.verified_references = [];
  const result = validateApprovedReviewItem(fixture);
  assert.equal(result.ok, false);
  assert.ok(result.errors.some(error => error.includes("reviewer")));
  assert.ok(result.errors.some(error => error.includes("reviewed_at")));
  assert.ok(result.errors.some(error => error.includes("verified reference")));
});

test("publication gate rejects unsafe verified source URLs", () => {
  const fixture = approvedFixture();
  fixture.review.verified_references = [{ title: "Unsafe", url: "http://example.com/source" }];
  const result = validateApprovedReviewItem(fixture);
  assert.equal(result.ok, false);
  assert.ok(result.errors.some(error => error.includes("safe HTTPS")));
});

test("publication gate rejects malformed records", () => {
  assert.equal(validateApprovedReviewItem(null).ok, false);
  assert.equal(validateApprovedReviewItem({}).ok, false);
});

import { handleKihaanReviewRequest } from "./kihaan-review-api.js";

function reviewEnv(overrides = {}) {
  return {
    KIHAAN_DB: {},
    KIHAAN_REVIEWER_EMAILS: "reviewer@example.org",
    KIHAAN_REVIEW_ORIGINS: "https://review.example.org",
    ...overrides
  };
}

function accessContext(email = "reviewer@example.org") {
  return { access: { async getIdentity() { return { email }; } } };
}

test("review API ignores non-review paths", async () => {
  const result = await handleKihaanReviewRequest(
    new Request("https://worker.example.org/chat", { method: "POST" }),
    reviewEnv(),
    accessContext()
  );
  assert.equal(result, null);
});

test("review API fails closed when Cloudflare Access did not authenticate", async () => {
  const result = await handleKihaanReviewRequest(
    new Request("https://worker.example.org/admin/reviews"),
    reviewEnv(),
    {}
  );
  assert.equal(result.status, 401);
});

test("review API rejects authenticated users outside the reviewer allowlist", async () => {
  const result = await handleKihaanReviewRequest(
    new Request("https://worker.example.org/admin/reviews"),
    reviewEnv(),
    accessContext("other@example.org")
  );
  assert.equal(result.status, 403);
});

test("review API rejects writes from unapproved browser origins", async () => {
  const result = await handleKihaanReviewRequest(
    new Request("https://worker.example.org/admin/reviews/4/decision", {
      method: "POST",
      headers: { origin: "https://attacker.example" },
      body: JSON.stringify({ status: "approved" })
    }),
    reviewEnv(),
    accessContext()
  );
  assert.equal(result.status, 403);
});

test("review API remains disabled until reviewer configuration is present", async () => {
  const result = await handleKihaanReviewRequest(
    new Request("https://worker.example.org/admin/reviews"),
    reviewEnv({ KIHAAN_REVIEWER_EMAILS: "" }),
    accessContext()
  );
  assert.equal(result.status, 503);
});

import stagingReviewWorker from "./kihaan-review-staging-worker.js";

test("staging review console rejects requests without Cloudflare Access", async () => {
  const response = await stagingReviewWorker.fetch(
    new Request("https://staging.example.org/"),
    { KIHAAN_DB: {}, KIHAAN_REVIEWER_EMAILS: "reviewer@example.org" },
    {}
  );
  assert.equal(response.status, 401);
  assert.equal(response.headers.get("content-type"), "application/json; charset=utf-8");
});

test("staging review console serves HTML only to an allowlisted Access identity", async () => {
  const response = await stagingReviewWorker.fetch(
    new Request("https://staging.example.org/"),
    { KIHAAN_DB: {}, KIHAAN_REVIEWER_EMAILS: "reviewer@example.org" },
    accessContext("reviewer@example.org")
  );
  assert.equal(response.status, 200);
  assert.match(response.headers.get("content-type"), /text\/html/);
  assert.match(await response.text(), /تأیید و انتشار در بانک آزمایشی/);
  assert.match(response.headers.get("content-security-policy"), /frame-ancestors 'none'/);
});

test("staging review console rejects non-allowlisted Access identities", async () => {
  const response = await stagingReviewWorker.fetch(
    new Request("https://staging.example.org/"),
    { KIHAAN_DB: {}, KIHAAN_REVIEWER_EMAILS: "reviewer@example.org" },
    accessContext("outsider@example.org")
  );
  assert.equal(response.status, 403);
});

test("staging review Worker does not expose unrelated public routes", async () => {
  const response = await stagingReviewWorker.fetch(
    new Request("https://staging.example.org/chat", { method: "POST" }),
    { KIHAAN_DB: {}, KIHAAN_REVIEWER_EMAILS: "reviewer@example.org" },
    accessContext("reviewer@example.org")
  );
  assert.equal(response.status, 404);
});


import kihaanWorker from "./kihaan-worker.js";

test("Kihaan answers online through Workers AI when no reviewed answer matches", async () => {
  let received;
  const response = await kihaanWorker.fetch(
    new Request("https://kihaan.example/chat", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ messages: [{ role: "user", content: "وضو چیست؟" }] })
    }),
    {
      AI: {
        async run(model, input) {
          received = { model, input };
          return { response: "وضو در اسلام..." };
        }
      }
    },
    {}
  );
  const data = await response.json();
  assert.equal(response.status, 200);
  assert.ok(data.reply.startsWith("وضو در اسلام..."));
  assert.match(data.reply, /یک صلوات هم برای سلامتی امام زمان/);
  assert.equal(data.answer_source, "workers_ai");
  assert.equal(received.model, "@cf/meta/llama-3.3-70b-instruct-fp8-fast");
  assert.match(received.input.messages[0].content, /کیهان/);
});

test("Kihaan does not repeat the salawat invitation after the first user turn", async () => {
  const response = await kihaanWorker.fetch(
    new Request("https://kihaan.example/chat", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ messages: [
        { role: "user", content: "وضو چیست؟" },
        { role: "assistant", content: "وضو..." },
        { role: "user", content: "نماز چیست؟" }
      ] })
    }),
    { AI: { async run() { return { response: "نماز عبادت است." }; } } },
    {}
  );
  const data = await response.json();
  assert.equal(response.status, 200);
  assert.equal(data.reply, "نماز عبادت است.");
  assert.doesNotMatch(data.reply, /صلوات/);
});

test("Kihaan prefers a published knowledge answer and uses the model only for Persian repair", async () => {
  const db = createDb([{
    id: 42, category: "quran", question: "قرآن چیست؟",
    answer: "کتاب هدایت است.", source_title: "منبع تأییدشده",
    source_url: "https://example.org/source", source_note: null
  }]);
  let modelCalls = 0;
  const response = await kihaanWorker.fetch(
    new Request("https://kihaan.example/chat", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ messages: [{ role: "user", content: "قرآن چیست؟" }] })
    }),
    {
      KIHAAN_DB: db,
      AI: { async run() { modelCalls += 1; return { response: "کتاب هدایت است." }; } }
    },
    {}
  );
  const data = await response.json();
  assert.equal(response.status, 200);
  assert.match(data.reply, /کتاب هدایت است/);
  assert.equal(data.answer_source, "kihaan_knowledge");
  assert.equal(modelCalls, 1, "only Persian repair should call the model for a reviewed answer");
});

test("Kihaan queues an unanswered question and still generates an online answer", async () => {
  const db = createDb([null, null, null]);
  let modelCalled = false;
  const response = await kihaanWorker.fetch(
    new Request("https://kihaan.example/chat", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ messages: [{ role: "user", content: "پرسش تازه دینی چیست؟" }] })
    }),
    {
      KIHAAN_DB: db,
      AI: { async run() { modelCalled = true; return { choices: [{ message: { content: "پاسخ آنلاین" } }] }; } }
    },
    {}
  );
  const data = await response.json();
  assert.equal(response.status, 200);
  assert.ok(data.reply.startsWith("پاسخ آنلاین"));
  assert.match(data.reply, /یک صلوات هم برای سلامتی امام زمان/);
  assert.equal(data.answer_source, "workers_ai");
  assert.equal(modelCalled, true);
  assert.match(db.calls.at(-1).sql, /INSERT OR IGNORE/);
});

test("Kihaan returns a clear service error when no online model is configured", async () => {
  const response = await kihaanWorker.fetch(
    new Request("https://kihaan.example/chat", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ messages: [{ role: "user", content: "سلام" }] })
    }),
    {},
    {}
  );
  assert.equal(response.status, 503);
  assert.match((await response.json()).error, /آماده نیست/);
});
