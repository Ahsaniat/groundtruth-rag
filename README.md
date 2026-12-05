# GroundTruth

A citation-grounded RAG evaluation service. GroundTruth does not stop at retrieving chunks and
asking a model. Every answer sentence is checked against the chunk it cites, and a fixed gold set
reports retrieval recall and faithfulness on every run.

Spring Boot 4.2 (Java 21), PostgreSQL 16 with pgvector, React and TypeScript, Docker Compose.
Runs fully local and free by default. An OpenAI-compatible model is optional.

![GroundTruth dashboard](docs/screenshots/01-ask.png)

## What it does

- Hybrid retrieval: PostgreSQL full-text search (`ts_rank_cd`, BM25-style) and pgvector cosine
  similarity, fused with reciprocal rank fusion and reranked on weighted query coverage.
- Grounded answers: each answer sentence carries the chunk id it came from. The default answerer
  is extractive, so every claim traces back to a retrieved chunk.
- Citation verification: a deterministic verifier flags uncited sentences, weak support, and
  numbers that do not appear in the cited evidence.
- Evaluation: 20 gold questions produce faithfulness, retrieval recall, citation recall, and
  expected-term hit rate, exported as Markdown and JSON.
- Operations: Flyway migrations, idempotent ingest, JSON logs, Micrometer metrics, separate liveness
  and corpus readiness checks, a non-root API container, and 56 backend tests.

## Architecture

```text
                        ┌──────────────────────────────┐
                        │  React + TypeScript (Vite)   │
                        │  ingest · ask · evaluate     │
                        └──────────────┬───────────────┘
                                       │ /api (nginx proxy)
                        ┌──────────────▼───────────────┐
                        │  Spring Boot 4.2 / Java 21   │
                        │                              │
   10 Markdown docs ───▶│  ingest: chunk → embed →     │
                        │          upsert (hash)       │
                        │                              │
   question ───────────▶│  retrieve: FTS + pgvector    │
                        │            → RRF → rerank    │
                        │                              │
                        │  answer: extractive baseline │
                        │          (or LLM via env)    │
                        │  verify: sentence ↔ cited    │
                        │          chunk               │
                        │  evaluate: 20 gold questions │
                        └───────┬──────────────┬───────┘
                                │              │
                 ┌──────────────▼───┐   ┌──────▼──────────────────┐
                 │ PostgreSQL 16    │   │ Local embedding service │
                 │ + pgvector       │   │ OpenAI-compatible       │
                 │ FTS + HNSW       │   │ /v1/embeddings          │
                 └──────────────────┘   └─────────────────────────┘
```

## Quickstart

Prerequisites: Docker with Compose v2, and about 8 GB of free disk. No API key is required.

```bash
docker compose up -d --build
```

Open **http://localhost:3000**. The API is on **http://localhost:8080**.

All four Compose ports are bound to `127.0.0.1`, not to every host interface. The web server proxies
`/api/` only; Actuator is not reachable through port 3000. CORS accepts only the origins listed in
`CORS_ALLOWED_ORIGINS` (default `http://localhost:3000,http://localhost:5173`).

The API ingests the seeded corpus on startup: 10 documents become 24 chunks. The Compose health check
waits for `/actuator/health/readiness`, which requires at least one document and no failed ingest. A
missing or empty corpus stops the API at startup with the reason in `docker compose logs api`; it does
not come up green with an empty corpus. Run the acceptance checks and the demo:

```bash
bash scripts/smoke-test.sh     # health, idempotent ingest, cited answer, eval report
bash scripts/demo.sh           # writes reports/demo-*.json and an eval report
```

Expected acceptance output, from a real run on 2026-12-05:

```text
health
meta
  docs: 10 chunks: 24 embedding: local-hash-384
ingest is idempotent
  scanned: 10 skipped: 10 chunksWritten: 0
ask returns a cited, verified answer
  answer: pgvector is a PostgreSQL extension ... The HNSW index builds a multi-layer graph ...
  citations: 1 faithfulness: 1.0
evaluation produces a report
  questions: 20 recall: 1.0 citationRecall: 0.95 faithfulness: 1.0
  stored runs: 1
PASS
```

## Screenshots

| The corpus register | Evaluation, every run |
|---|---|
| ![Corpus](docs/screenshots/02-corpus.png) | ![Evaluation](docs/screenshots/03-evaluation.png) |

These are captures of the running Compose stack, not mock-ups. The layout holds at 360, 768 and 1440
pixels:

![Ask view at 360 pixels](docs/screenshots/04-ask-360.png)

## Latest evaluation

| Metric | Value | Definition |
|---|---:|---|
| Retrieval recall@6 | 100.0% | a chunk from a gold supporting document is in the top 6 |
| Citation recall | 95.0% | the answer cites a gold supporting document |
| Faithfulness | 100.0% | answer sentences are supported by their cited chunk |
| Expected-term hit | 90.0% | the answer contains at least one gold expected term |
| Mean ask latency | 9 to 38 ms | retrieve, answer, and verify on a warm stack |

One citation miss remains in the report: "What does retrieval recall at k measure?" retrieves the
right document, but the extractive answerer prefers a sentence from the chunking document. The
per-question table and the Markdown report show it. A regression harness should keep that miss
visible.

The evaluation has limits. The gold set is 20 questions written against a 10-document corpus, so
retrieval recall is document-level. The verifier is a lexical entailment proxy, not an NLI model.
With the extractive answerer, faithfulness is high by construction. It becomes a real test when
`ANSWER_MODE=llm` is enabled.

## How it works

### 1. Ingest

`corpus/*.md` is read in filename order. Each document is split by a heading-aware paragraph chunker
with a target of 180 words and a 40-word sentence overlap, embedded, and written in one transaction.
A SHA-256 content hash makes re-ingest idempotent: an unchanged document is skipped, and a changed
document has its chunks replaced. Chunk ids are deterministic UUIDs derived from the document slug
and ordinal.

### 2. Retrieve

Two lists are fetched from the same table:

- lexical: `ts_rank_cd(tsv, websearch_to_tsquery(...))` over a GIN-indexed generated `tsvector`;
- dense: cosine similarity (`<=>`) over an HNSW-indexed `vector(384)` column.

The two lists are fused with reciprocal rank fusion (`1 / (60 + rank)`), then reranked with named
features: the RRF score, query-term coverage in the chunk, and query-term coverage in the heading.
There is no hidden model, so each ranking decision can be explained.

### 3. Answer

The default answerer is extractive. It selects corpus sentences with high weighted query coverage,
keeps only candidates close to the best match, and attaches the source chunk to each sentence. This
keeps the demo free, deterministic, and traceable to evidence.

Set `ANSWER_MODE=llm` plus `LLM_BASE_URL`, `LLM_API_KEY`, and `LLM_MODEL` to use any
OpenAI-compatible chat endpoint. The prompt requires a chunk id in square brackets after every
sentence. Parse failures leave sentences uncited, and the verifier flags them.

### 4. Verify

For each answer sentence, the verifier computes the share of its content words present in the cited
chunk. It flags:

- no citation;
- a citation to a chunk that is not in the retrieved evidence;
- support below 0.65;
- any number in the sentence that does not appear in the cited chunk.

It is deliberately simple and fast enough to run on every request. Unit tests cover supported,
hallucinated, uncited, wrong-chunk, and wrong-number cases.

### 5. Evaluate

`POST /api/eval/run` asks all 20 gold questions, records per-question retrieval and citation hits
and faithfulness, stores the run in PostgreSQL, and writes `reports/eval-<runId>.md` and `.json`.
The dashboard shows the metrics, the per-question table, and a download link.

## API

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/meta` | document and chunk counts, embedding and answer mode |
| `POST` | `/api/ingest` | idempotent re-ingest of `corpus/` |
| `GET` | `/api/ingest/status` | per-document chunks, hashes, last run |
| `POST` | `/api/ask` | `{ "question": "...", "topK": 6 }` returns answer, citations, verifier report |
| `POST` | `/api/eval/run` | run the gold set and write the report |
| `GET` | `/api/eval/runs` | recent runs and metrics |
| `GET` | `/api/eval/runs/{id}` | one run with Markdown |
| `GET` | `/api/eval/runs/{id}/report` | Markdown report |
| `GET` | `/actuator/health` | health on the API port, status only |
| `GET` | `/actuator/prometheus` | Prometheus metrics on the API port, not through the web port |

Example:

```bash
curl -s -X POST http://localhost:8080/api/ask \
  -H 'Content-Type: application/json' \
  -d '{"question":"Which index does pgvector use for approximate nearest neighbour search?","topK":6}'
```

## Configuration

All settings are environment variables. The defaults work with Compose.

| Variable | Default | Notes |
|---|---|---|
| `EMBEDDING_MODE` | `hash` local, `http` in Compose | `hash` runs in-process; `http` calls an OpenAI-compatible endpoint |
| `EMBEDDING_BASE_URL` | `http://embedding:8080/v1` | any `/v1/embeddings` endpoint |
| `EMBEDDING_MODEL` | `local-hash-384` | model name sent to the endpoint |
| `EMBEDDING_DIM` | `384` | must match the model and the database column; set before the first migration |
| `ANSWER_MODE` | `extractive` | `llm` enables the configured chat endpoint |
| `LLM_BASE_URL` / `LLM_API_KEY` / `LLM_MODEL` | empty | OpenAI-compatible chat completions |
| `RETRIEVAL_TOP_K` | `6` | final chunks given to the answerer |
| `RETRIEVAL_VECTOR_K` / `RETRIEVAL_LEXICAL_K` | `30` | first-stage candidates per retriever |
| `RETRIEVAL_RRF_K` | `60` | RRF constant |
| `INGEST_ON_STARTUP` | `true` in Compose | seed the corpus automatically |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://localhost:5173` | comma-separated browser origins allowed to call `/api/**` |
| `DATABASE_USER` / `DATABASE_PASSWORD` | `groundtruth_app` / `groundtruth_app` | DML-only runtime role |
| `FLYWAY_USER` / `FLYWAY_PASSWORD` | `groundtruth` / `groundtruth` | owner role for migrations only |

The bundled embedding service is a deterministic lexical embedder over hashed unigrams and
bigrams, not a neural model. It exists so the demo runs offline with no downloads. To use a real
embedding model, point `EMBEDDING_BASE_URL` at it, set `EMBEDDING_DIM`, and recreate the database
volume, because the pgvector column dimension is fixed by the first migration.

## Local development

Backend:

```bash
cd backend
./mvnw test
./mvnw spring-boot:run
```

Frontend:

```bash
cd frontend
npm ci
npm run dev        # proxies /api to localhost:8080
```

For local runs, start PostgreSQL and the embedding service with Compose, or use
`EMBEDDING_MODE=hash` and any PostgreSQL 16 with pgvector. The default datasource is
`jdbc:postgresql://localhost:5433/groundtruth` with the DML-only runtime role
`groundtruth_app` / `groundtruth_app`. Flyway connects as the owner
`groundtruth` / `groundtruth` (`FLYWAY_USER`, `FLYWAY_PASSWORD`) and owns all DDL. The runtime role
cannot create, alter or drop tables; it has DML on the four application tables and the ingest
sequence only.

## Tests and evidence

| Check | Result | Evidence |
|---|---|---|
| Backend tests | 56 passed | `reports/qa-report-002.md` |
| Frontend production build | passed, 238.7 kB JS and 10.4 kB CSS | `reports/frontend-build.log` |
| Compose stack | db, embedding, api, web healthy | `docker compose ps` |
| Acceptance script | PASS | `reports/smoke-test.log` |
| Evaluation | 20 questions, report generated | `reports/eval-<runId>.md`, `reports/demo-eval.json` |
| Metrics endpoint | counters and timers present | `reports/metrics-sample.txt` |
| CI | backend verify, frontend build and browser smoke on three viewports | `.github/workflows/ci.yml` |

The 56 tests cover text handling, chunking and overlap, embeddings, retrieval and reranking, sentence
selection, the five verifier outcomes, the API contract and the data path.

## Repository layout

```text
backend/            Spring Boot API, Flyway migration, 56 tests
frontend/           React + TypeScript dashboard (Vite, nginx)
embedding-service/  dependency-free OpenAI-compatible embedding service
corpus/             10 original CC0 technical documents and 20 gold questions
docs/               one-page plan, build and ops note, screenshots
scripts/            demo.sh and smoke-test.sh (acceptance)
reports/            command output and evaluation artifacts
docker-compose.yml  db, embedding, api, web
```

## Design decisions

- PostgreSQL for both indexes: one transaction updates a document and its chunks, and there is no
  second datastore to operate. pgvector's HNSW index is enough at this corpus size.
- RRF instead of score addition: lexical and cosine scores are not comparable, and rank fusion
  needs no calibration.
- Extractive default: a free, deterministic baseline makes the verifier and evaluation real rather
  than dependent on a paid key. The LLM path is an optional upgrade, not a hidden dependency.
- Failures stay visible: unsupported sentences are returned and flagged, not silently dropped, and
  the evaluation keeps its one citation miss in the report.

## Corpus and licensing

The ten documents in `corpus/` were written for this project and released as CC0-1.0. They are
sample technical notes, not copies of third-party articles, so the repository has no external
content licence to track. The gold questions were written against the corpus and are versioned with
it.

## Not in Phase 1

Authentication and multi-tenancy, a document upload UI, OCR and PDF ingestion, reranker training,
Kubernetes, and public deployment.
