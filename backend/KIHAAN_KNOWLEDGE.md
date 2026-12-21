# Kihaan Knowledge Engine

## Scope and trust model

The first release is a religious/Islamic knowledge base. Only reviewed and published
answers are returned to users. Newly asked questions are placed in
`kihaan_research_queue`; they are not automatically treated as facts or published.

Every published answer must carry a source title, source URL, reviewer identity,
and review timestamp. Jurisprudential answers must identify the school/marja context
and must not be presented as universal rulings when they are not.

## D1 setup

Create a Cloudflare D1 database, then apply:

```sh
wrangler d1 execute KIHAAN_DB --remote --file=backend/migrations/0001_kihaan_knowledge.sql
```

Bind the database in the Worker as `KIHAAN_DB`. Do not deploy the knowledge-aware
Worker until the binding exists and the migration has succeeded.

## Current implementation boundary

The first implementation provides exact/conservative phrase lookup and a durable
unanswered-question queue. It deliberately does not invent answers and does not
publish unreviewed web results. The online research adapter and reviewer workflow
are a subsequent step; they require a selected search provider and an authenticated
review process. The initial 1,000-answer corpus must be curated and source-checked,
not fabricated from generic templates.
