# Kihaan online answer backend

The Android app calls the public `/chat` endpoint on the Cloudflare Worker. The
Worker runs online inference through a Cloudflare Workers AI binding; no model
API key is embedded in the Android app.

## Production bindings

The canonical configuration is `backend/wrangler.toml`:

- `AI`: Cloudflare Workers AI binding, using
  `@cf/meta/llama-3.3-70b-instruct-fp8-fast`.
- `KIHAAN_DB`: the production `kihaan-knowledge` D1 database.

The Worker checks the reviewed knowledge base first. If a published answer
matches, it returns that answer and its source. If there is no match, it adds
the question to `kihaan_research_queue` and still generates an online answer
through Workers AI. Unreviewed candidate answers are never served as facts.

## Deploy

From this directory, run:

```sh
npx wrangler deploy
```

Cloudflare Workers AI usage is metered; review the account's current Workers AI
pricing and usage limits before increasing traffic. Configure rate limiting
and abuse controls before a broad public launch.

## Safety

- Never commit model-provider credentials or embed them in the APK.
- Kihaan is limited to Quranic and Islamic topics.
- The model is instructed not to invent Quran or hadith quotations, to state
  uncertainty, and to distinguish jurisprudential schools and authorities.
- Model-generated answers are informational, not a personal fatwa. Verify
  consequential rulings with a qualified scholar.
- Only human-reviewed and published D1 answers are returned as reviewed
  knowledge. New questions are queued for review and are not auto-published.
- The separate review staging Worker remains isolated from production.
