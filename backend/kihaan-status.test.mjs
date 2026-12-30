import test from "node:test";
import assert from "node:assert/strict";
import worker, { isAliKhameneiStatusQuestion, hasForeignScript, cleanPersianReply } from "./kihaan-worker.js";

test("detects Persian questions that ask whether Ayatollah Ali Khamenei is alive or leader", () => {
  assert.equal(isAliKhameneiStatusQuestion("آیا سید علی حسینی خامنه‌ای هنوز در قید حیات است؟"), true);
  assert.equal(isAliKhameneiStatusQuestion("آیت‌الله خامنه ای شهید شده‌اند؟"), true);
  assert.equal(isAliKhameneiStatusQuestion("آیا خامنه‌ای رهبر فعلی ایران است؟"), true);
});

test("does not intercept unrelated religious questions", () => {
  assert.equal(isAliKhameneiStatusQuestion("دعای کمیل چه زمانی خوانده می‌شود؟"), false);
  assert.equal(isAliKhameneiStatusQuestion("زندگی‌نامه امام علی چیست؟"), false);
});

test("verified status guard runs before knowledge lookup and model inference", async () => {
  const request = new Request("https://example.test/chat", {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({
      messages: [{ role: "user", content: "آیا سید علی حسینی خامنه‌ای هنوز در قید حیات است؟" }]
    })
  });
  const env = {
    KIHAAN_DB: { prepare() { throw new Error("Knowledge lookup should not run"); } },
    AI: { async run() { throw new Error("Model inference should not run"); } }
  };
  const response = await worker.fetch(request, env, {});
  assert.equal(response.status, 200);
  const payload = await response.json();
  assert.equal(payload.answer_source, "verified_fact_guard");
  assert.match(payload.reply, /به شهادت رسیدند/);
  assert.match(payload.reply, /apnews\.com/);
});


test("detects and removes accented Latin-script words in Persian replies", () => {
  const leaked = "این یک پاسخ فارسی با واژهٔ ویتنامی vấnده است.";
  assert.equal(hasForeignScript(leaked), true);
  assert.equal(cleanPersianReply(leaked), "این یک پاسخ فارسی با واژهٔ ویتنامی ده است.");
  assert.equal(hasForeignScript("این پاسخ کاملاً فارسی است."), false);
});
