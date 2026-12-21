# Kihaan Knowledge Engine

## Scope and trust model

The first release is a religious/Islamic knowledge base. Only reviewed and published
answers are returned to users. Newly asked questions are placed in
`kihaan_research_queue`; they are not automatically treated as facts or published.

Every published answer must carry a source title, source URL, reviewer identity,
and review timestamp. Jurisprudential answers must identify the school/marja context
and must not be presented as universal rulings when they are not.

## D1 setup

A D1 database named `kihaan-knowledge` has been provisioned in the EU jurisdiction. Its database ID is `ae23fd9d-bcfb-44b4-b883-b2e78ad289d7`. The initial schema and FTS5 migration have been applied and smoke-tested in that database. The Worker is not yet bound to it and no production traffic has been switched.\n\nApply both migrations to any fresh environment, in order:

```sh
wrangler d1 execute KIHAAN_DB --remote --file=backend/migrations/0001_kihaan_knowledge.sql\nwrangler d1 execute KIHAAN_DB --remote --file=backend/migrations/0002_kihaan_knowledge_fts.sql
```

Bind the database in the Worker as `KIHAAN_DB`. Do not deploy the knowledge-aware
Worker until the binding exists and the migration has succeeded.

## Current implementation boundary

The first implementation provides exact lookup, FTS5 token matching and a conservative phrase fallback, plus a durable
unanswered-question queue. It deliberately does not invent answers and does not
publish unreviewed web results. The online research adapter and authenticated reviewer UI/API are not implemented yet. Migration 0003 defines isolated review staging and an append-only decision history, but is not applied to the provisioned D1 database. It must not be exposed until authenticated reviewer identity, authorization, CSRF/origin protection, and audit handling are implemented and tested. The initial 100-answer seed is a candidate review batch only. Each item has explicit pending review metadata; no item is approved or published. A qualified reviewer must verify the Quran references, translation/tafsir context, and wording before approval. The initial 1,000-answer corpus must be curated and source-checked, not fabricated from generic templates.

## Unit tests

The knowledge helper has Node.js built-in tests covering Persian/Arabic normalization,
empty input handling, published exact matches, lookup misses, and research-queue
insertion. Run them from the repository root with:

```sh
node --experimental-default-type=module --test backend/kihaan-knowledge.test.mjs
```

These tests use a small D1 statement mock; they do not replace a remote D1 migration
or Worker integration smoke test.

## Human review staging (migration 0003)

Migration `0003_kihaan_human_review.sql` creates `kihaan_content_reviews` for
isolated candidate answers and `kihaan_review_events` for decision history.
Allowed states are `pending`, `needs_revision`, `approved`, and `rejected`.
Approval requires a reviewer identity, review timestamp, and verified source
references. The migration is committed but deliberately not applied to the remote
D1 database; no public/admin review endpoint exists yet.

Never copy a seed item into `kihaan_knowledge` merely because it exists in the
JSON file. Only a separate, authenticated, audited approval/import operation may
publish an item after checking its status and verified references.

## Offline publication gate

`backend/kihaan-review-import.js` exports the pure function
`validateApprovedReviewItem(item)`. It permits conversion to a
`status: published` knowledge record only when the review state is exactly
`approved`, the reviewer and UTC review timestamp are present, the question
and answer are non-empty, and at least one verified reference has a title and
a safe HTTPS URL. Pending, needs-revision, rejected, malformed, and incomplete
records return validation errors and no publishable record.

This helper performs no network access and writes nothing to D1. It is a
publication safety gate for a future authenticated import command, not an
approval interface and not evidence that any seed item has been reviewed.

## Authenticated review API (not enabled in production)

The Worker now routes `/admin/reviews` requests to
`backend/kihaan-review-api.js`. The API uses the Workers runtime
`ctx.access.getIdentity()` identity (not a caller-supplied header), then
checks the normalized email against the explicit
`KIHAAN_REVIEWER_EMAILS` allowlist. Writes also require an exact match in
`KIHAAN_REVIEW_ORIGINS`; the review API does not enable wildcard CORS.

Before enabling this API in any environment:

1. Apply migration 0003 to that environment's D1 database.
2. Bind that database as `KIHAAN_DB`.
3. Create a Cloudflare Access application scoped only to the review hostname
   and `/admin/*` path. Do not protect the public `/chat` endpoint as part
   of this review-only application.
4. Configure an Access allow policy for the intended reviewer identities.
5. Set `KIHAAN_REVIEWER_EMAILS` to the exact comma-separated reviewer email
   allowlist and `KIHAAN_REVIEW_ORIGINS` to the exact allowed review-console
   origin(s). Do not use wildcard origins.
6. Test authenticated, unauthenticated, non-allowlisted, invalid-origin,
   duplicate-question, and concurrent-decision behavior in an isolated
   environment before any production rollout.

Endpoints:
- `GET /admin/reviews?status=pending&limit=30` — list review items.
- `GET /admin/reviews/:id` — read one item.
- `POST /admin/reviews/:id/decision` — decide with
  `{ "status": "approved", "verified_sources": [{ "title": "...", "url": "https://..." }] }`,
  or `{ "status": "needs_revision", "note": "..." }`, or
  `{ "status": "rejected", "note": "..." }`.

Approval requires verified HTTPS references, records the Access-authenticated
reviewer and timestamp, appends an audit event, and inserts the published
knowledge row. Finalized items cannot be decided again. Non-approved decisions
never create a published knowledge row. The API intentionally has no public
seed-import endpoint and does not expose pending records without Access.

This is code scaffolding only. No Access application/policy, D1 migration,
Worker binding, environment variable, or deployment has been configured by
this change; the endpoints therefore remain fail-closed until those steps are
completed.
