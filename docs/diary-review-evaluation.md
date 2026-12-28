# Phase I offline diary retrieval evaluation

`OfflineReviewEvaluationTest` runs the production
`RelaMindAppRagCustomAdvisorFactory.createDiaryDocumentRetriever` and Spring AI
`VectorStoreDocumentRetriever` against `SimpleVectorStore`. The embedding model
is a deterministic fixed-vocabulary cosine provider; no online model, personal
data, substring matching, or precomputed retrieval result is used. Gold IDs are
relevance judgments, not retrieved-output annotations.

The synthetic corpus includes an answerable walk sample, two jointly relevant
sleep records, a no-evidence concert query, conflicting temporal energy records,
an unrelated-owner record, and a non-diary record. The production retriever's
owner/type filter is exercised. A separate production `DiaryReviewService`
sample checks time-window exclusion and passes raw known plus unknown citation
UUIDs through the real sanitizer.

Metrics:

- **Recall@5**: supported queries for which every gold relevant ID appears in
  the first five retrieved documents, divided by supported queries.
- **Citation coverage**: supported queries whose deterministic fake provider
  emits at least one retrieved document ID, divided by supported queries.
- **Citation validity**: emitted IDs matching a retrieved diary document for
  the configured owner, divided by all emitted IDs.
- **Unsupported answers**: abstention samples for which the fake provider emits
  a citation; the target is zero.

Acceptance thresholds are Recall@5 >= 0.85, citation coverage = 1.0, citation
validity = 1.0, and unsupported answers = 0. Those numeric values are retained
from the uncommitted Phase I draft inspected in `/Users/Admin/orca/RelaMind`;
they were not found in versioned requirements and should be treated as
provisional pending owner confirmation. The sample judgments are synthetic
fixtures defined in the test.

Observed deterministic fixture result: Recall@5 = 3/3 (1.00), citation
coverage = 3/3 (1.00), citation validity = 5/5 (1.00), unsupported answers =
0/1. The separate review-window sample excludes its one out-of-window diary
record; the sanitizer keeps the one known citation and drops the unknown UUID
and its unsupported-only observation.

Run offline evaluation:

```sh
sh ./mvnw -q -Dtest=OfflineReviewEvaluationTest test
```

The fake provider only checks retrieval-to-citation wiring. It does not measure
semantic entailment or real model hallucination. Real PostgreSQL persistence
and outbox coverage is isolated in `DiaryRepositoryPostgresIntegrationTest`,
tagged `external`; run it with:

```sh
sh ./mvnw -q -Ppostgres-integration -Dtest=DiaryRepositoryPostgresIntegrationTest test
```

That integration test needs Docker/Testcontainers or a compatible Docker
runtime. PostgreSQL 16 is the container image selected by the test.

## Index reliability

Flyway owns schema versions V1 (canonical diary tables) and V2 (index outbox).
An existing unmanaged schema is baselined at version 0, then the idempotent V1
and V2 migrations are applied without dropping canonical rows. Subsequent schema
changes must use a new migration; applied files are not edited in place.

PostgreSQL outbox upserts use `ON CONFLICT`; H2 uses its separate `MERGE` branch
for offline tests. Each enqueue replaces a generation UUID, and success/failure
updates include that generation so a worker cannot acknowledge newer work that
arrived during replay. Recovery is controlled through
`DiaryService.retryPendingIndexOperations()`. `rebuildVectorIndex()` deletes
the configured owner's diary projection, writes all canonical rows, and returns
the canonical/projected ID lists for reconciliation.
