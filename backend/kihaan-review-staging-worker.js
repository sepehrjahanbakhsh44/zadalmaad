import { handleKihaanReviewRequest } from "./kihaan-review-api.js";

const HEADERS = {
  "content-type": "application/json; charset=utf-8",
  "cache-control": "no-store",
  "x-content-type-options": "nosniff"
};

export default {
  async fetch(request, env, ctx) {
    const path = new URL(request.url).pathname;
    if (!path.startsWith("/admin/reviews")) {
      return new Response(JSON.stringify({ error: "Not found." }), {
        status: 404,
        headers: HEADERS
      });
    }

    try {
      const result = await handleKihaanReviewRequest(request, env, ctx);
      return result || new Response(JSON.stringify({ error: "Not found." }), {
        status: 404,
        headers: HEADERS
      });
    } catch {
      return new Response(JSON.stringify({ error: "Review service unavailable." }), {
        status: 503,
        headers: HEADERS
      });
    }
  }
};
