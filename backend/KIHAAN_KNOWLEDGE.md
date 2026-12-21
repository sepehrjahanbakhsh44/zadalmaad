# Kihaan Knowledge Engine

## Scope and trust model

The first release is a religious/Islamic knowledge base. Only reviewed and published
answers are returned to users. Newly asked questions are placed in
`kihaan_research_queue`; they are not automatically treated as facts or published.

Every published answer must carry a source title, source URL, reviewer identity,
and review timestamp. Jurisprudential answers must identify the school/marja context
and must not be presented as universal rulings when they are not.

## Production D1

A D1 database named `kihaan-knowledge` is provisioned in the EU jurisdiction
(ID: `ae23fd9d-bcfb-44b4-b883-b2e78ad289d7`). Migrations 0001 and 0002 have
been applied and FTS5 smoke-tested there. The production Worker is not bound to
this database by the knowledge-engine branch; no production traffic has been
switched.

## Isolated review staging

A separate EU D1 database named `kihaan-review-staging` has been created
(ID: `33c0869f-8974-4d4a-aac4-857906f9a364`). Migrations 0001, 0002 and 0003
were successfully applied to this staging database only.

The 100 candidate entries from `backend/seeds/kihaan-initial-100-review.json`
were imported into `kihaan_content_reviews` under batch `initial-100-v1`.
All 100 are still `pending`; 100 `submitted` audit events were recorded;
the staging `kihaan_knowledge` table contains zero published rows. These are
candidate answers, not qualified religious approvals.

A separate review-only Worker named `kihaan-review-staging` is deployed at:

`https://kihaan-review-staging.zadalmaad-api.workers.dev/`

The hostname is protected by a Cloudflare Access self-hosted application with
an exact-email allow policy. The Worker is bound only to the staging D1 database
and exposes no public chat or OpenAI fallback. Its root path serves the review
console; `/admin/reviews` is the JSON API. The review console requires the
reviewer to open and check at least one HTTPS source before approving. The
Worker's own email allowlist is an additional authorization check.

The staging Access organization is named `Kihaan Review`. Its authentication
domain is `crimson-sunset-8012.cloudflareaccess.com`. The Access application
has an eight-hour session duration and its allow policy is restricted to the
configured reviewer identity. No production Worker Access policy was changed.

## Review workflow

The review API uses Workers runtime `ctx.access.getIdentity()` (not a
caller-supplied identity header), then checks the normalized email against
`KIHAAN_REVIEWER_EMAILS`. Writes require an exact match in
`KIHAAN_REVIEW_ORIGINS`; wildcard CORS is not enabled.

Endpoints:
- `GET /admin/reviews?status=pending&limit=30` — list review items.
- `GET /admin/reviews/:id` — read one item.
- `POST /admin/reviews/:id/decision` — decide with
  `{ "status": "approved", "verified_sources": [{ "title": "...", "url": "https://..." }] }`,
  or `{ "status": "needs_revision", "note": "..." }`, or
  `{ "status": "rejected", "note": "..." }`.

Approval requires verified HTTPS references, records the Access-authenticated
reviewer and timestamp, appends an audit event, and inserts the published
knowledge row in the same D1 batch. Finalized items cannot be decided again.
Non-approved decisions never create a published knowledge row. There is no
public seed-import endpoint.

## Publication gate

`backend/kihaan-review-import.js` exports the pure function
`validateApprovedReviewItem(item)`. It permits conversion to a
`status: published` knowledge record only when the review state is exactly
`approved`, the reviewer and UTC review timestamp are present, the question
and answer are non-empty, and at least one verified reference has a title and
a safe HTTPS URL. Pending, needs-revision, rejected, malformed, and incomplete
records return validation errors and no publishable record.

## Current limitations and safety boundaries

- The review console and API are deployed only to the isolated staging Worker.
- No migration 0003 or staging binding was applied to the production database or Worker.
- No seed answer has been approved; a qualified reviewer must verify Quran references,
  translation/tafsir context, and wording before approval.
- The online research adapter is not implemented.
- The staging endpoint is protected by Access, but a live browser sign-in and a
  human decision have not yet been completed from the user's authenticated session.
- Do not merge PR #83 or deploy the knowledge-aware Worker to production without
  explicit approval and a separate production rollout review.

## Unit tests

Run from the repository root:

```sh
node --experimental-default-type=module --test backend/kihaan-knowledge.test.mjs
```

These tests use a D1 statement mock. They do not replace the remote staging D1
schema checks or an authenticated browser workflow test.
