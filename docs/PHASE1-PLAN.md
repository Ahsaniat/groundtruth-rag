# GroundTruth: Phase 1 Plan (one page)

**Goal.** Ship a citation-grounded RAG evaluation service that is credible in a code review:
retrieval, answer synthesis, per-sentence citation verification, and a measured evaluation
report, all runnable with one `docker compose up`, free by default.

**Why it is portfolio-grade.** Most student RAG projects stop at vector search and an LLM answer.
GroundTruth treats grounding as a *testable property*: every answer sentence is checked against
the chunk it cites, and the system reports faithfulness and retrieval recall on a gold set.

## Architecture

```text
React + TypeScript dashboard
        |  /api (nginx proxy)
Spring Boot 4.2 / Java 21 API
   |-- Ingest: chunk -> embed -> upsert (idempotent by content hash)
   |-- Retrieval: Postgres full-text (lexical) + pgvector (dense) -> RRF -> rerank
   |-- Answer: extractive baseline (default) or OpenAI-compatible LLM (env)
   |-- Verifier: sentence vs cited chunk support -> flags unsupported claims
   |-- Evaluation: 20 gold questions -> faithfulness + recall@k report (JSON + Markdown)
   |-- Observability: JSON logs, Micrometer, /actuator/prometheus
PostgreSQL 16 + pgvector          Local OpenAI-compatible embedding service
```

## Scope and acceptance (Phase 1)

| # | Deliverable | How it is proven |
|---|---|---|
| 1 | Compose stack: db, embedding, api, web | `docker compose up -d` then health checks |
| 2 | 10-document seeded corpus, idempotent re-ingest | second ingest reports `skipped=10`, `chunksWritten=0` |
| 3 | Hybrid retrieval + rerank | `/api/ask` returns ranked chunks and citations |
| 4 | Citation verifier | unit tests: supported sentence passes, hallucinated sentence is flagged |
| 5 | Evaluation: 20 gold questions | `/api/eval/run` writes Markdown and JSON with measured numbers |
| 6 | Dashboard | ingest status, ask, citations + flags, eval report |
| 7 | Tests, logs, metrics, README | `./mvnw test`, `npm run build`, `/actuator/prometheus`, real outputs in `reports/` |

## Non-goals (Phase 1)

Multi-tenant auth, document upload UI, production LLM tuning, fine-tuning, Kubernetes.
The LLM path is optional; the default extractive answerer keeps the demo free and deterministic.

## Risks and mitigations

- **No paid API** → deterministic local hash embedder by default; OpenAI-compatible endpoint via env.
- **Circular eval** → gold questions are written independently of chunk boundaries and scored by
  document-level recall; the limitation is stated in the README.
- **"Looks like a tutorial"** → verifier, RRF rerank, idempotent ingest, metrics and an eval report
  are the differentiators, each covered by tests.

## Delivery

Atomic commits per task, a zip of the repository **with `.git` history**, and this plan first.
No GitHub push. Every claim in the README is backed by a command output in `reports/`.
