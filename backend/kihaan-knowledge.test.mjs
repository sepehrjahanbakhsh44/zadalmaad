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
