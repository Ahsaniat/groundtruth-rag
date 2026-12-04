# GroundTruth

**A citation-grounded RAG evaluation service.** GroundTruth does not stop at "retrieve chunks and
ask a model". Every answer sentence is checked against the chunk it cites, and a fixed gold set
reports retrieval recall and faithfulness on every run.

Spring Boot 3 (Java 21) · PostgreSQL 16 + pgvector · React + TypeScript · Docker Compose.
Runs fully local and free by default; an OpenAI-compatible model is optional.

![GroundTruth dashboard](docs/screenshots/01-dashboard.png)

## What it proves

- **Hybrid retrieval** — PostgreSQL full-text (`ts_rank_cd`, BM25-style) and pgvector cosine
  similarity, fused with reciprocal rank fusion and reranked on weighted query coverage.
- **Grounded answers** — each answer sentence carries the chunk id it came from; the default
  answerer is extractive, so claims are traceable by construction.
- **Citation verification** — a deterministic verifier flags uncited sentences, weak support and
  numbers that do not appear in the cited evidence.
- **Measured quality** — 20 gold questions produce faithfulness, retrieval recall, citation recall
  and expected-term hit rate, exported as Markdown and JSON.
- **Operational substance** — Flyway migrations, idempotent ingest, JSON logs, Micrometer metrics,
  health checks, non-root API container, 24 JUnit tests.

## Architecture

```text
                        ┌──────────────────────────────┐
                        │  React + TypeScript (Vite)   │
                        │  ingest · ask · evaluate     │
                        └──────────────┬───────────────┘
                                       │ /api (nginx proxy)
                        ┌──────────────▼───────────────┐
                        │  Spring Boot 3 / Java 21     │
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

Prerequisites: Docker with Compose v2 (8 GB free disk is comfortable). No API key is required.

```bash
docker compose up -d --build
```

Then open **http://localhost:3000**. The API is on **http://localhost:8080**.

The API ingests the seeded corpus on startup (10 documents → 24 chunks). Run the acceptance checks
and the demo:

```bash
bash scripts/smoke-test.sh     # health, idempotent ingest, cited answer, eval report
bash scripts/demo.sh           # writes reports/demo-*.json and an eval report
```

Expected acceptance output (real run, 2026-12-05):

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
  stored runs: 14
PASS
```

## Screenshots

| Answer with citations | Evaluation report |
|---|---|
| ![Answer](docs/screenshots/02-answer-with-citations.png) | ![Evaluation](docs/screenshots/03-evaluation.png) |

These are real captures of the running Compose stack, not mock-ups.

## Latest evaluation

| Metric | Value | Definition |
|---|---:|---|
| Retrieval recall@6 | 100.0% | a chunk from a gold supporting document is in the top 6 |
| Citation recall | 95.0% | the answer cites a gold supporting document |
| Faithfulness | 100.0% | answer sentences supported by their cited chunk |
| Expected-term hit | 90.0% | answer contains at least one gold expected term |
| Mean ask latency | ~9–38 ms | retrieve + answer + verify, warm stack |

The one citation miss is real and is kept: *"What does retrieval recall at k measure?"* retrieves
the right document but the extractive answerer prefers a sentence from the chunking document. The
per-question table and the Markdown report show it. That is what a regression harness is for.

Limitations are stated in the report: the gold set is 20 self-authored questions over a 10-document
corpus, retrieval recall is document-level, and the verifier is a lexical entailment proxy, not an
NLI model. With the extractive answerer, faithfulness is high by construction; it becomes a real
test when `ANSWER_MODE=llm` is enabled.

## How it works

### 1. Ingest

`corpus/*.md` is read in filename order. Each document is split by a heading-aware paragraph chunker
(target 180 words, 40-word sentence overlap), embedded, and written in one transaction. A SHA-256
content hash makes re-ingest idempotent: an unchanged document is skipped, a changed one has its
chunks replaced. Chunk ids are deterministic UUIDs derived from document slug and ordinal.

### 2. Retrieve

Two lists are fetched from the same table:

- lexical: `ts_rank_cd(tsv, websearch_to_tsquery(...))` over a GIN-indexed generated `tsvector`;
- dense: cosine similarity (`<=>`) over an HNSW-indexed `vector(384)` column.

The two lists are fused with reciprocal rank fusion (`1 / (60 + rank)`), then reranked with named
features: RRF score, query-term coverage in the chunk and in the heading. There is no hidden model,
so a ranking decision can be explained.

### 3. Answer

The default answerer is **extractive**: it selects corpus sentences with high weighted query
coverage, keeps only candidates close to the best match, and attaches the source chunk to each
sentence. This keeps the demo free, deterministic and honest about its evidence.

Set `ANSWER_MODE=llm` plus `LLM_BASE_URL`, `LLM_API_KEY` and `LLM_MODEL` to use any OpenAI-compatible
chat endpoint. The prompt requires a chunk id in square brackets after every sentence; parse
failures leave sentences uncited and the verifier flags them.

### 4. Verify

For each answer sentence, the verifier computes the share of its content words present in the cited
chunk. It flags:

- no citation;
- a citation to a chunk that is not in the retrieved evidence;
- support below 0.65;
- any number in the sentence that does not appear in the cited chunk.

It is deliberately simple and fast enough to run on every request. Unit tests cover supported,
hallucinated, uncited, wrong-chunk and wrong-number cases.

### 5. Evaluate

`POST /api/eval/run` asks all 20 gold questions, records per-question retrieval/citation hits and
faithfulness, stores the run in PostgreSQL, and writes `reports/eval-<runId>.md` and `.json`.
The dashboard shows the metrics, the per-question table and a download link.

## API

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/meta` | document/chunk counts, embedding and answer mode |
| `POST` | `/api/ingest` | idempotent re-ingest of `corpus/` |
| `GET` | `/api/ingest/status` | per-document chunks, hashes, last run |
| `POST` | `/api/ask` | `{ "question": "...", "topK": 6 }` → answer, citations, verifier report |
| `POST` | `/api/eval/run` | run the gold set, write the report |
| `GET` | `/api/eval/runs` | recent runs and metrics |
| `GET` | `/api/eval/runs/{id}` | one run with Markdown |
| `GET` | `/api/eval/runs/{id}/report` | Markdown report |
| `GET` | `/actuator/health` | health |
| `GET` | `/actuator/prometheus` | Prometheus metrics |

Example:

```bash
curl -s -X POST http://localhost:8080/api/ask \
  -H 'Content-Type: application/json' \
  -d '{"question":"Which index does pgvector use for approximate nearest neighbour search?","topK":6}'
```

## Configuration

All settings are environment variables; defaults work with Compose.

| Variable | Default | Notes |
|---|---|---|
| `EMBEDDING_MODE` | `hash` local, `http` in Compose | `hash` is in-process; `http` calls an OpenAI-compatible endpoint |
| `EMBEDDING_BASE_URL` | `http://embedding:8080/v1` | any `/v1/embeddings` endpoint |
| `EMBEDDING_MODEL` | `local-hash-384` | model name sent to the endpoint |
| `EMBEDDING_DIM` | `384` | must match the model and the database column; set before first migration |
| `ANSWER_MODE` | `extractive` | `llm` enables the configured chat endpoint |
| `LLM_BASE_URL` / `LLM_API_KEY` / `LLM_MODEL` | empty | OpenAI-compatible chat completions |
| `RETRIEVAL_TOP_K` | `6` | final chunks given to the answerer |
| `RETRIEVAL_VECTOR_K` / `RETRIEVAL_LEXICAL_K` | `30` | first-stage candidates per retriever |
| `RETRIEVAL_RRF_K` | `60` | RRF constant |
| `INGEST_ON_STARTUP` | `true` in Compose | seed the corpus automatically |

The bundled embedding service is a **deterministic lexical embedder** (hashed unigrams and bigrams),
not a neural model. It exists so the demo runs offline with no downloads. Swap in a real embedding
model by pointing `EMBEDDING_BASE_URL` at it; set `EMBEDDING_DIM` and re-create the database volume,
because the pgvector column dimension is fixed by the first migration.

## Local development

Backend:

```bash
cd backend
mvn test
mvn spring-boot:run
```

Frontend:

```bash
cd frontend
npm ci
npm run dev        # proxies /api to localhost:8080
```

For local runs, start PostgreSQL and the embedding service with Compose, or use
`EMBEDDING_MODE=hash` and any PostgreSQL 16 with pgvector. The default datasource is
`jdbc:postgresql://localhost:5433/groundtruth` (user/password `groundtruth`).

## Tests and evidence

| Check | Result | Evidence |
|---|---|---|
| Backend unit tests | 24 passed | `reports/backend-tests.log` |
| Frontend production build | passed, 238.7 kB JS / 10.4 kB CSS | `reports/frontend-build.log` |
| Compose stack | db, embedding, api, web healthy | `docker compose ps` |
| Acceptance script | PASS | `reports/smoke-test.log` |
| Evaluation | 20 questions, report generated | `reports/eval-*/report.md`, `reports/demo-eval.json` |
| Metrics endpoint | counters and timers present | `reports/metrics-sample.txt` |

The 24 tests cover text handling, chunking and overlap, embeddings, RRF/reranking, sentence
selection and the five verifier outcomes.

## Repository layout

```text
backend/            Spring Boot API, Flyway migration, 24 tests
frontend/           React + TypeScript dashboard (Vite, nginx)
embedding-service/  dependency-free OpenAI-compatible embedding service
corpus/             10 original CC0 technical documents + 20 gold questions
docs/               one-page plan, build/ops note, real screenshots
scripts/            demo.sh and smoke-test.sh (acceptance)
reports/            real command output and evaluation artifacts
docker-compose.yml  db + embedding + api + web
```

## Design decisions

- **PostgreSQL for both indexes.** One transaction can update a document and its chunks; no second
  datastore to operate. pgvector's HNSW index is enough for this corpus size.
- **RRF instead of score addition.** Lexical and cosine scores are not comparable; rank fusion needs
  no calibration and is easy to explain.
- **Extractive default.** A free, deterministic baseline makes the verifier and evaluation real
  rather than dependent on a paid key. The LLM path is an optional upgrade, not a hidden dependency.
- **Fail visible.** Unsupported sentences are returned and flagged, not silently dropped. The eval
  keeps its one citation miss in the report.

## Corpus and licensing

The ten documents in `corpus/` were written for this project and released as CC0-1.0. They are
sample technical notes, not copies of third-party articles, so the repository has no external
content licence to track. The gold questions were written against the corpus and are versioned with
it.

## Not in Phase 1

Authentication and multi-tenancy, document upload UI, OCR/PDF ingestion, reranker training,
Kubernetes, CI pipeline and public deployment. The repo is not pushed to GitHub; the deliverable is
the git history and this working tree.
