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
publish unreviewed web results. The online research adapter and reviewer workflow
are a subsequent step; they require a selected search provider and an authenticated
review process. The initial 1,000-answer corpus must be curated and source-checked,
not fabricated from generic templates.

## Unit tests

The knowledge helper has Node.js built-in tests covering Persian/Arabic normalization,
empty input handling, published exact matches, lookup misses, and research-queue
insertion. Run them from the repository root with:

```sh
node --experimental-default-type=module --test backend/kihaan-knowledge.test.mjs
```

These tests use a small D1 statement mock; they do not replace a remote D1 migration
or Worker integration smoke test.
