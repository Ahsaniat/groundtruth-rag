# ADR-001: GroundTruth Phase 1 architecture and deliverable gate

| Field | Value |
|---|---|
| Status | Accepted with conditions: stack accepted, "Phase 1 done" not accepted |
| Date | 2026-12-05 |
| Owner | System Designer |
| Project | groundtruth |
| Rigor tier | Tier 2: Production. A maintained product with a dashboard, a database and a public claim about measured quality. |
| Review budget class | T3: architecture, security boundary and full-repo review, read-only |
| Supersedes | None. This is the retrospective gate for a build that started without one. |
| Related | `pm/architecture-review-001.md`, `pm/testability-note-001.md`, `docs/PHASE1-PLAN.md` |

## 0. Gate statement

GroundTruth Phase 1 was built before an ADR, a Designer gate or a QA testability review existed. This ADR does not
retroactively make that build compliant. It does three things:

1. It records the architecture that exists and classifies the deliverable.
2. It accepts the stack as the Phase 1 baseline, with named conditions.
3. It lists what must close before Phase 1 can be called done.

The product is not "done" at the date of this ADR. The code is coherent and the core idea is sound; the release
discipline around it is not. Conditions C1 to C11 in section 12 are the difference between a good demo and a product.

Sign-off:

| Role | Name | State | Artifact |
|---|---|---|---|
| System Designer | this bot | Signed 2026-12-05 | this ADR |
| Designer | engaged concurrently | Pending | `design/` research and mockups exist; `design/README.md` and `design/spec.md` do not |
| QA | not yet engaged | Pending | `pm/testability-note-001.md` is a proposal, not a QA sign-off |
| Project Manager | not yet engaged | Pending | work packages and risk register |
| Human owner | final authority | Pending | acceptance of conditions and any scope change |

## 1. Decision

**GroundTruth Phase 1 is a product, not a prototype.**

Keep the current shape:

- Spring Boot 3 API on Java 21, Maven, Flyway, JUnit.
- PostgreSQL 16 with pgvector for both lexical and dense retrieval.
- React 19 and TypeScript on Vite, served by nginx.
- A small OpenAI-compatible embedding service, used as an adapter.
- Docker Compose as the only supported deployment for Phase 1.

The decision is conditional. The following are not negotiable for product status:

- the local trust boundary must be enforced, not merely documented;
- the core retrieval path must have database and API integration tests in CI;
- the framework line must be supported with security patches;
- the embedding model identity must be part of ingest idempotency;
- UI work must pass the Designer gate before it is extended.

**Rejected alternative:** classify the repository as a disposable prototype because it is a portfolio piece. That
would lower the bar for tests, security and support. The repository already has the structure of a product: a build,
a migration, two test suites, container images and a runbook. Calling it a prototype now would be a label change to
avoid the product bar, not a factual description.

## 2. Context

### 2.1 Problem

A developer or reviewer needs to ask questions over a small trusted corpus and see, per sentence, whether the answer
is supported by the chunk it cites. The system must also report retrieval recall and faithfulness on a fixed gold
set so a change can be judged as a regression or an improvement. It must run locally, with no paid API key, on a
small machine.

### 2.2 Actors

| Actor | Job | Trust level |
|---|---|---|
| Reviewer or recruiter | Open the dashboard, ask a question, inspect citations, download an evaluation report | Untrusted network input, but trusted not to attack a local stack |
| Developer or operator | Start the stack, re-ingest a corpus, run the gold set, read logs and metrics | Trusted operator |
| Future tenant user (not Phase 1) | Use an isolated corpus and its own evaluation history | Untrusted, requires isolation |
| Future operator (not Phase 1) | Deploy, monitor, back up, patch | Privileged |

### 2.3 Quality goals

| ID | Goal | Why it matters |
|---|---|---|
| QG-1 | Every answer sentence is traceable to a retrieved chunk | This is the product claim, not a feature |
| QG-2 | The evaluation is reproducible on a clean volume | A quality number that cannot be reproduced is marketing |
| QG-3 | One command starts a queryable stack | The primary review path |
| QG-4 | The default path is free and offline | Cost and privacy constraint |
| QG-5 | Retrieval is explainable per result | RRF and coverage features are inspectable, no hidden reranker |

### 2.4 Constraints

- One small host: the agency budget document assumes an 11 GB, 4-thread machine. Compose must stay lightweight.
- No paid API required. An OpenAI-compatible endpoint is optional.
- The corpus is small and trusted in Phase 1: 10 CC0 documents, 24 chunks.
- The repository is already built and is read-only for this review. No production code changes are made here.
- No client PII, no secrets in artifacts.

### 2.5 Non-goals for Phase 1

Authentication, multi-tenancy, document upload, OCR and PDF ingestion, reranker training, Kubernetes, a CI pipeline,
and public deployment are out of scope. The README states the same list at `README.md:281`.

The absence of a CI pipeline is a Phase 1 non-goal. It is still a condition for calling the result a product, because
the repository claims 24 passing tests and a build, and neither is enforced on change.

### 2.6 Assumptions and unknowns

Ranked by impact times uncertainty:

| ID | Assumption | Impact | Uncertainty | Status | Consequence if wrong |
|---|---|---|---|---|---|
| A1 | Phase 1 is used only on a trusted local machine, never exposed publicly | High | Medium | Not enforced | Unauthenticated ingest, eval and LLM spend; see C1 |
| A2 | The corpus stays small and trusted (under 100 documents, CC0) | High | Medium | Explicit in README | Prompt injection, recall and latency degradation; see C5 and section 11 |
| A3 | The extractive answerer is an acceptable default, and LLM mode is opt-in | High | Low | True in code | Faithfulness is high by construction; metric claim weakens |
| A4 | The embedding dimension stays 384 for the life of a database volume | Medium | Medium | Fixed in migration | Volume rebuild required; see C5 |
| A5 | One operator runs the stack; no concurrent writers | Medium | Low | True today | Ingest is serialized in process, but not across replicas |
| A6 | A lexical verifier is an acceptable proxy for entailment in Phase 1 | High | Medium | Stated in README | Overstated faithfulness; QA must test the limit cases |

The three unknowns that most change the design are A1, A6 and A2, in that order. A1 is a boundary problem. A6 is a
truthfulness problem. A2 becomes a security problem the moment upload exists.

## 3. Deliverable type

**Product.** Evidence:

- A real build: `backend/pom.xml:7` to `:12`, `frontend/package.json:6` to `:10`.
- A schema migration: `backend/src/main/resources/db/migration/V1__init.sql`.
- Automated tests: 6 test classes, 24 tests, recorded in `reports/backend-tests.log`.
- Container images and a Compose topology: `docker-compose.yml:1` to `:78`.
- A runbook and measured evidence: `docs/BUILD-AND-OPS.md`, `reports/`.

Product consequences:

- A broken change must fail a check before merge. Today nothing runs automatically.
- A supported framework and base image are part of the product, not an implementation detail.
- Accessibility, responsive behaviour and security boundaries are requirements. They are not polish added later.
- The README's measured claims must be reproducible from the current commit.

## 4. Stack and repository structure

### 4.1 Stack decision

| Layer | Choice | Version in repo | Role | Notes |
|---|---|---|---|---|
| API | Spring Boot, Java 21 | 3.4.5, `backend/pom.xml:10` | HTTP, ingest, retrieval, answer, verify, eval | Upgrade required: 3.4 OSS support ended 2025-12-31 |
| Build | Maven | image `maven:3.9`, `backend/Dockerfile:2` | Reproducible jar | No Maven wrapper in the repo |
| Data | PostgreSQL + pgvector | image `pgvector/pgvector:pg16`, `docker-compose.yml:5` | Documents, chunks, FTS, HNSW, eval runs | One datastore for both indexes; correct at this size |
| Embeddings | Python 3.12 service | `embedding-service/Dockerfile:1` | OpenAI-compatible `/v1/embeddings` | Deterministic lexical hash embedder, not neural |
| UI | React 19, TypeScript 5.8, Vite 6 | `frontend/package.json:12` to `:20` | Dashboard | `tsc --noEmit` gates the build |
| Web server | nginx 1.27 alpine | `frontend/Dockerfile:8` | Static assets and `/api` proxy | Also proxies `/actuator/`, which is a boundary issue |
| Runtime | Docker Compose v2 | `docker-compose.yml` | Local topology | No restart policy, no resource limits |
| Observability | Micrometer, Prometheus, JSON logs | `backend/pom.xml:42` to `:45`, `:64` to `:68` | Counters, timers, structured logs | Health details are public by default |

The API is a modular monolith with package boundaries by capability: `ingest`, `retrieval`, `answer`, `verify`,
`eval`, `db`, `web`, `config`. The embedding service is a separate process because it is an external contract
(`/v1/embeddings`) and a replaceable adapter, not because it needs independent scaling. This is a service split, not
microservices. There is no message broker, no separate vector database and no second relational store.

### 4.2 Repository structure

```text
backend/                  Spring Boot API and tests
  src/main/java/.../      ingest, retrieval, answer, verify, eval, db, web, config
  src/main/resources/     application.yml, Flyway V1, logback JSON
  src/test/java/...       six unit test classes
frontend/                 React + TypeScript dashboard
  src/components/         AskPanel, EvalPanel, IngestPanel, ui primitives
  src/api.ts, types.ts    typed client and API contract mirror
  nginx.conf              static hosting and reverse proxy
embedding-service/        Python OpenAI-compatible embedder
corpus/                   10 CC0 documents and gold-questions.jsonl
docs/                     plan, build and ops note, screenshots
scripts/                  smoke-test.sh, demo.sh
reports/                  captured command output and eval artifacts
docker-compose.yml        db, embedding, api, web
```

Ownership rule: `pm/`, `qa/`, `audit/` and `design/` are governance artifacts, not application code. `pm/` did not
exist before this ADR. A Designer pass started `design/research/` and `design/mockups/` concurrently with this review;
neither pass writes application code.

### 4.3 Design space at gate time

This section is reconstructed at gate time. It records the options a gate should have compared, not a claim that the
original build compared them.

**Option A, boring baseline: current stack.**
Spring Boot monolith, one PostgreSQL with pgvector, React dashboard, local embedding adapter, Compose.
Steelman: fewest moving parts that still gives transactional ingest, two retrieval modes, a typed UI and a real
build. Every dependency is mainstream and replaceable. The operator can debug the whole path with SQL and logs.
Weakness: Java and a separate Python service are more surface than a single-language prototype, and Compose is not a
production orchestrator.

**Option B, aggressive: managed and serverless.**
Hosted Postgres with pgvector or a managed vector database, serverless API, hosted embedding and chat models, a
hosted frontend. Steelman: fastest path to a public link, elastic scale, managed backups, no host to patch. Best if
the goal is a demo that outsiders can open.
Weakness: recurring cost, vendor lock-in, data egress, key management, cold starts and a much larger security
boundary. It also contradicts the free, offline, reproducible constraint. A reviewer cannot reproduce the stack from
the repository alone.

**Option C, inverted: evaluation harness first, no dashboard.**
A CLI or notebook that ingests a folder, runs a gold set, and writes Markdown and JSON. SQLite with a vector
extension or in-process cosine similarity would be enough for 24 chunks. Steelman: strongest evidence per unit of
effort. The product claim is evaluation quality, not UI. A reviewer can read one command and one report.
Weakness: it fails the stated product surface. Phase 2 upload, per-document status and comparison dashboards would
require a new application, not an extension.

### 4.4 Weighted decision

Scores 1 to 5, higher is better. Weights reflect a product deliverable with a dashboard, not a pure research harness.

| Criterion | Weight | A baseline | B managed | C harness |
|---|---:|---:|---:|---:|
| Credible product demo | 20% | 4 | 5 | 3 |
| Reproducibility from repo | 15% | 5 | 2 | 5 |
| Operating cost | 15% | 5 | 2 | 5 |
| Testability | 15% | 4 | 3 | 5 |
| Security surface (smaller is better score) | 10% | 4 | 3 | 5 |
| Extensibility to Phase 2 | 15% | 3 | 5 | 2 |
| Product surface fit | 10% | 5 | 5 | 1 |
| **Weighted total** | **100%** | **4.25** | **3.60** | **3.75** |

Option A wins under product weighting. Option C wins if the human reclassifies the deliverable as a prototype or a
research harness. That reclassification is a human decision, not an engineering default. Option B is rejected for
Phase 1 because it breaks the offline and reproducible constraints and adds cost and data egress before there is a
user who needs them.

Sensitivity: if "operating cost" and "reproducibility" rise to 25% each and "credible product demo" falls to 10%,
Option C wins. The decision is therefore sensitive to deliverable type. That is why section 1 fixes the type first.

### 4.5 Door classification

| Decision | Door | Cost to reverse | Consequence |
|---|---|---|---|
| Spring Boot and PostgreSQL | Two-way | Medium: rewrite API or schema access | Acceptable |
| No `tenant_id` in schema | Hard to reverse once real tenants exist | High: migration, backfill, query audit, RLS | Must be designed before tenant one, not after |
| Chunk id derived from slug and ordinal | Hard to reverse for stored citations | High: old eval runs point at ids that may no longer exist | Version chunking before the first external report |
| pgvector dimension fixed in V1 | One-way without a volume rebuild | Medium: re-embed and recreate | Documented; must be enforced |
| `/api` unversioned | Two-way | Low while the only client is this frontend | Version before a third-party client |
| Single dark theme | Two-way | Low: tokens and CSS | Acceptable, but a Designer decision |

### 4.6 Build, test and deploy path

**Local build and run**

```bash
# Whole stack
docker compose up -d --build
curl -fsS http://localhost:8080/actuator/health
bash scripts/smoke-test.sh

# Backend only, with PostgreSQL and the embedding service already running
cd backend
mvn test
mvn spring-boot:run

# Frontend only
cd frontend
npm ci
npm run dev        # Vite on 5173, proxies /api to 8080
npm run build      # tsc --noEmit then vite build
```

Evidence: `README.md:56` to `:89`, `docs/BUILD-AND-OPS.md:16` to `:35`, `frontend/package.json:6` to `:10`,
`reports/backend-tests.log`, `reports/frontend-build.log`.

**Images**

| Image | Build | Runtime |
|---|---|---|
| `api` | Maven build stage, `backend/Dockerfile:1` to `:7` | JRE 21, non-root, corpus copied in, `backend/Dockerfile:10` to `:20` |
| `web` | Node 22 build, `frontend/Dockerfile:1` to `:6` | nginx 1.27 alpine, static files and proxy, `:8` to `:13` |
| `embedding` | Python 3.12 slim, `embedding-service/Dockerfile:1` to `:13` | Standard library HTTP server, no third-party package |
| `db` | Upstream `pgvector/pgvector:pg16` | Named volume `pgdata`, `docker-compose.yml:4` to `:18` |

**Test path**

| Level | Command | Enforced today |
|---|---|---|
| Unit | `mvn test` | No, manual |
| Frontend typecheck and build | `npm run build` | No, manual |
| Acceptance | `bash scripts/smoke-test.sh` | No, manual, needs a live stack |
| Integration, contract, browser | Does not exist | No, condition C3 |

**Deploy path for Phase 1**

Single host, loopback only, Compose as the supervisor. No public URL. Reports persist in the bind mount
`./reports` (`docker-compose.yml:55` to `:56`); the database persists in the named volume. There is no restart policy,
no resource limit, no TLS and no backup. That is acceptable only because Phase 1 is local.

**Deploy path for Phase 2 (target, not built)**

1. CI builds and scans the three images, tags by commit, and pushes to a registry.
2. A single small VPS or the agency host runs Compose behind a TLS reverse proxy. Only 443 is published.
3. Flyway runs as a release step with a migration role, not at application startup with an owner role.
4. PostgreSQL is either managed with point-in-time recovery or backed up nightly with a restore drill.
5. Metrics and logs go to a local Prometheus and log store with retention; alerts cover error rate, latency, disk and
   failed ingest.
6. A rollback is the previous image tag plus a forward-compatible migration. No destructive migration in the same
   release as a feature.

This path is a direction, not an approved Phase 2 design. It becomes an ADR when Phase 2 is scoped.

## 5. Data and trust

### 5.1 Data inventory and classification

| Data | Where | Classification | Retention in Phase 1 | Notes |
|---|---|---|---|---|
| Corpus Markdown | `corpus/`, image at `/app/corpus` | Public, CC0-1.0 | Life of repo | Trusted input; still untrusted for prompt injection once LLM mode is on |
| Documents and chunks | PostgreSQL `documents`, `chunks` | Public content plus operational metadata | Life of volume | Content hash, source path, licence |
| Embeddings | `chunks.embedding vector(384)` | Derived public data | Life of volume | Model identity is not stored; see C5 |
| Ingest runs | `ingest_runs.stats` JSONB | Internal operational | Life of volume | Counts and timing |
| Questions | Request body, INFO log, response | Potentially personal | Not defined | Full text is logged at `AnswerService.java:71` |
| Answers and citations | Response, not stored for ask | Derived from public corpus | Ephemeral | Eval answers are summarised into reports |
| Evaluation runs | `eval_runs` and `reports/*.md`, `*.json` | Internal quality record | Indefinite | No deletion path |
| Metrics | `/actuator/prometheus` | Internal operational | Process lifetime | Question text is not a label, good |
| Secrets | Environment: DB password, optional LLM key | Secret | Process lifetime | Defaults are committed for local use |

### 5.2 Data flows

```text
L0  Operator browser
      |  HTTP, no auth, CORS wildcard today
      v
L1  web (nginx :3000)  --- static assets
      |  /api proxy, /actuator proxy
      v
L2  api (Spring Boot :8080)
      |            |                    |
      | JDBC       | HTTP /v1/embeddings| HTTPS chat completions (optional)
      v            v                    v
   PostgreSQL   embedding service    external LLM provider
   :5432        :8080 in network     egress, bearer key
      |
      +--> reports/ bind mount on host
```

Trust boundaries:

| Hop | Data crossing | Control required | Status |
|---|---|---|---|
| Browser to web | Question, topK, no identity | TLS or loopback only, input size limit, CORS allowlist | Not enforced: ports bind all interfaces, CORS is `*` |
| Web to api | Raw request and response | Internal network, no direct host exposure of api | Partial: api also publishes 8080 |
| api to db | SQL and corpus content | Parameterised SQL, least-privilege role, credentials from env | SQL is parameterised; app user is the database owner |
| api to embedding | Chunk text and question | Internal network, no auth, bounded payload | Acceptable inside the Compose network; embedding port is also published |
| api to LLM | Question, retrieved chunks, optional key | Explicit opt-in, data egress disclosure, timeout | Opt-in is explicit; egress is documented in the README |
| api to reports | Markdown and JSON | Filesystem permissions, no path from user input | Path is fixed by config; reports volume is writable |
| Actuator | Health, metrics, environment hints | Internal only, details off | Not enforced: `show-details: always`, proxied by nginx |

### 5.3 STRIDE summary for the Phase 1 trust domain

| Threat | Scenario | Current control | Residual risk |
|---|---|---|---|
| Spoofing | Anyone who reaches port 8080 acts as the operator | None | High if the host is shared or the port is tunnelled |
| Tampering | A caller triggers ingest after changing files in the corpus mount | Content hash detects change; no signature | Low in the trusted local model |
| Repudiation | No actor identity on ingest or eval runs | Logs only | Medium: cannot attribute a run |
| Information disclosure | Actuator details, question logs, corpus paths in error messages, reports on disk | Partial | Medium: error handler returns exception messages |
| Denial of service | Repeated `/api/ingest` or `/api/eval/run`; LLM spend | In-process `synchronized` only | Medium: no rate limit, no quota |
| Elevation of privilege | No roles exist; DB user is owner | Non-root API container | Low today, blocking in Phase 2 |
| Prompt injection | A malicious corpus document instructs the LLM | Verifier flags unsupported sentences after the fact | High if untrusted upload is added; no pre-prompt defence |

The most important security statement in this ADR: **Phase 1 is safe only inside one trusted host.** The repository
currently documents that intent (`docs/BUILD-AND-OPS.md:69` to `:74`) but does not enforce it. See C1.

## 6. Data model

### 6.1 Logical model

```text
documents 1 ---- n chunks
    id (PK, UUID, deterministic from slug)
    slug (unique), title, source_path, content_hash, license, created_at, updated_at

chunks
    id (PK, deterministic from slug + ordinal)
    document_id (FK, cascade delete)
    ordinal, heading, content, word_count, embedding vector(384)
    tsv generated from content
    unique (document_id, ordinal)

ingest_runs
    id (bigserial), started_at, finished_at, stats jsonb

eval_runs
    id (UUID), created_at, top_k, metrics jsonb, report_md text
```

Physical definition: `backend/src/main/resources/db/migration/V1__init.sql:1` to `:44`.
Indexes: HNSW cosine on `embedding`, GIN on `tsv`, btree on `document_id` (`V1__init.sql:27` to `:29`).

### 6.2 Integrity rules

- A document is identified by `slug`, unique. A changed content hash replaces all its chunks in one transaction
  (`IngestService.java:122` to `:126`).
- Chunk ids are deterministic: `UUID.nameUUIDFromBytes("chunk:" + slug + ":" + ordinal)`
  (`IngestService.java:113`). This makes citations stable across re-ingest only while chunking and ordinals are
  stable.
- Embedding dimension is a Flyway placeholder fixed at first migration (`application.yml:14` to `:16`,
  `V1__init.sql:21`). Changing it requires a new volume.
- `eval_runs` has no foreign key to a corpus version. A report cannot prove which chunks it scored.
- `eval_runs.report_md` duplicates `reports/eval-<id>.md`. The database is the durable source; the file is an export.

### 6.3 Required schema changes

| ID | Change | Reason | When |
|---|---|---|---|
| D1 | Add `embedding_model`, `embedding_dim` and a corpus/ingest config version to `documents` or a new `corpus_meta` table | Content hash alone cannot detect a model change; stale vectors are invisible | Before any model change, C5 |
| D2 | Add `corpus_hash` or `chunking_version` to `eval_runs` | Reproducibility: a report must name the corpus and chunker it scored | Phase 2 |
| D3 | Add `tenant_id` with composite uniques and row-level security policies | Phase 2 isolation | Before tenant one, not after |
| D4 | Add a retention or deletion path for questions and eval runs | Privacy and disk growth | Before any external user, C7 |
| D5 | Add a least-privilege database role | The app currently connects as the database owner created by the image | Before public deployment, C1/C4 |

### 6.4 Retention

| Data | Phase 1 | Product target |
|---|---|---|
| Questions in logs | Indefinite, Docker default log rotation | Not logged at INFO; debug only, with a retention window |
| Eval runs and reports | Indefinite | Retained by project policy, with delete and export |
| Ingest runs | Indefinite | Last N runs plus aggregates |
| Corpus | Life of repo | Versioned with licence metadata |

## 7. API contracts

### 7.1 Canonical contract

Base path: `/api`. Content type: `application/json`, except the report endpoint (`text/markdown`).
Error envelope: `{ "error": "<code>", "message": "<safe text>" }` (`ApiExceptionHandler.java:17` to `:41`).

| Method | Path | Request | Success | Errors | Notes |
|---|---|---|---|---|---|
| GET | `/api/meta` | none | 200: service, embeddingModel, embeddingMode, embeddingDimension, answerMode, llmConfigured, topK, documentCount, chunkCount | 500 | Cheap status for the header |
| POST | `/api/ingest` | empty body | 200: IngestStats | 400 bad corpus, 500 internal | Idempotent by content hash; serialized in process |
| GET | `/api/ingest/status` | none | 200: IngestStatus with documents and lastRun | 500 | Returns content hashes and paths |
| POST | `/api/ask` | `{ question: string, topK?: int }` | 200: AskResponse with answer, citations, verifier, retrieval, latencyMs | 400 invalid, 500 internal | `question` must be 1 to 2000 characters; `topK` 1 to 20, default 6 |
| POST | `/api/eval/run` | `{ topK?: int }` or empty | 200: EvalReport | 400, 500, 504 risk in LLM mode | Synchronous; 20 questions |
| GET | `/api/eval/runs` | none | 200: array of EvalRunSummary, newest first, limit 20 | 500 | No pagination yet |
| GET | `/api/eval/runs/{id}` | UUID path | 200: EvalRun with Markdown | 400 bad UUID, 404 unknown | |
| GET | `/api/eval/runs/{id}/report` | UUID path | 200: `text/markdown` | 404 | Download path used by the UI |
| GET | `/actuator/health` | none | 200 UP or DOWN | | Internal only |
| GET | `/actuator/prometheus` | none | 200 text | | Internal only |

### 7.2 Validation rules

| Field | Rule | Current code | Action |
|---|---|---|---|
| `question` | 1 to 2000 characters after trim; reject control characters | `@NotBlank` only (`ApiControllers.java:43`) | Add `@Size(max = 2000)` and a trim; C6 |
| `topK` | 1 to 20, default from config | Ask clamps in `RetrievalService.java:30`; eval does not clamp (`EvalService.java:51`) | Clamp once at the boundary and echo the effective value; C6 |
| Request body | 64 KB cap | Tomcat default | Set explicitly at the proxy and the app |
| UUID path | Valid UUID; 400 on parse error | Spring returns 400 | Keep; add a contract test |
| Eval concurrency | One run at a time per instance | No guard | Add a lock or a job state; C11 |

### 7.3 Compatibility policy

- Additive fields are allowed without a version bump.
- Removing or renaming a field, changing a type, or changing the meaning of a metric requires `/api/v2` or a
  coordinated frontend release.
- Metrics definitions are part of the contract. `retrievalRecall` is document-level. It must not be relabelled
  chunk-level without a version change.
- The report Markdown is a human artifact, not a stable machine contract. JSON is the contract.

### 7.4 Current deviations from the canonical contract

| Deviation | Evidence | Severity |
|---|---|---|
| Eval `topK` is not validated; the report can label a run `@1000` while retrieval used 20 | `EvalService.java:51`, `:66`; `RetrievalService.java:30` | Medium |
| No maximum question length | `ApiControllers.java:43` | Medium |
| A missing corpus returns 400 `request_failed`, not 503 | `ApiExceptionHandler.java:30` to `:34` | Low |
| Error messages can contain filesystem paths from `IllegalStateException` | `IngestService.java:66`, `:78`; `ApiExceptionHandler.java:33` | Medium |
| No request size limit at the app or proxy | `nginx.conf:14` to `:20` | Low |

## 8. Auth and tenant boundary

### 8.1 Phase 1: one trust domain, no auth

There is no Spring Security dependency (`backend/pom.xml:25` to `:75`), no filter, no API key and no user model. Every
caller is the operator. This is acceptable **only** if all of the following are true:

| Boundary condition | Current state | Required |
|---|---|---|
| Services bind to loopback only | No: `${port}:${container}` publishes on all host interfaces (`docker-compose.yml:11`, `:26`, `:54`, `:72`) | Bind `127.0.0.1:<port>:<port>` for db, embedding, api and web |
| CORS is restricted to the dashboard origin | No: `allowedOriginPatterns("*")` (`WebConfig.java:11` to `:13`) | Allow `http://localhost:3000` and the configured dev origin only |
| Actuator is internal only | No: prometheus and health are proxied by nginx (`nginx.conf:22` to `:25`); health details are always shown (`application.yml:50` to `:52`) | Do not proxy actuator; expose health without details; keep metrics on an internal port |
| No public tunnel or reverse proxy | Operator responsibility | Add a startup warning if the host is not loopback |
| Corpus is trusted | Yes: CC0 seed only | Keep upload out until injection controls exist |
| Secrets are not committed | No: local DB password defaults are in Compose and `application.yml` | Accept for local only; use `.env` for anything shared |

If any condition is false, Phase 1 is an unauthenticated remote code and data path with a paid-API spend risk. That
is not a hypothetical: `/api/ingest` and `/api/eval/run` are POST endpoints with no auth or rate limit.

### 8.2 Phase 2 target boundary

When a second user or tenant appears, the design must change before the feature, not after:

- **Identity:** OIDC through a reverse proxy or Spring Security, or API keys for machine clients. No hand-rolled
  password store.
- **Tenant key:** `tenant_id UUID NOT NULL` on `documents`, `chunks`, `ingest_runs`, `eval_runs`; composite unique
  `(tenant_id, slug)`; every retrieval query takes a mandatory tenant argument.
- **Isolation:** PostgreSQL row-level security as a second layer, not the only layer. One repository method per query,
  reviewed for the tenant predicate.
- **Corpus storage:** per-tenant prefix or directory; no path built from a user string.
- **Quotas:** per-tenant ask rate, eval concurrency, storage and LLM token budget.
- **Audit:** who ingested, who ran an eval, which tenant, when.
- **Deletion:** per-tenant export and delete, including reports and embeddings.

The cross-tenant leak path to test first: dense retrieval and lexical retrieval are separate SQL statements
(`ChunkRepository.java:59` and `:78`). A tenant filter added to one and not the other leaks rows. The regression test
must insert two tenants with overlapping terms and assert zero cross-tenant chunks for both retrieval modes.

## 9. Non-functional requirements

Targets are for a warm local stack on the agency machine unless stated. "Current" is what the repository evidences,
not what it hopes.

| ID | Requirement | Target | Current | Evidence | Gap |
|---|---|---|---|---|---|
| PERF-1 | Ask latency, extractive, warm, single user | p95 <= 500 ms | Mean 26.2 ms over 42 asks, max 93 ms | `reports/metrics-sample.txt` | No p95, no concurrent load; E3 single run |
| PERF-2 | Ask latency, LLM mode | p95 <= 10 s, hard cap 60 s | Not measured | `LlmAnswerer.java:65` | No timeout test, no provider variance |
| PERF-3 | Eval run, 20 questions, extractive | <= 60 s | Not measured alone; 20 asks at ~26 ms plus overhead suggests under 2 s | Derived from PERF-1 | E1 estimate, not measured |
| PERF-4 | Eval run, LLM mode | <= 90 s, or asynchronous with a job id | Can reach 20 x 60 s, above the 120 s proxy timeout | `EvalService.java:54` to `:64`, `LlmAnswerer.java:65`, `nginx.conf:19` | C11 |
| PERF-5 | Ingest, 10 unchanged docs | <= 5 s | 15 ms for a skipped run | `reports/demo-ingest.json` | Cold embed path not measured |
| PERF-6 | Ingest, 10 changed docs | <= 30 s | Not measured | None | E0 |
| AVAIL-1 | A healthy container means a queryable corpus | Health DOWN until ingest completes | Startup ingest failure is logged and swallowed | `StartupIngestRunner.java:26` to `:30`; `docker-compose.yml:62` to `:67` | C2 |
| A11Y-1 | WCAG 2.2 AA for the dashboard | Keyboard, focus, contrast, reduced motion, semantics | Partial: focus rings exist; faint text and motion gaps | `styles.css:335` to `:342`, `:11`, `:466` to `:470`, `:177` to `:189` | C8 |
| RESP-1 | Usable at 360, 768 and 1280 px, no page-level horizontal scroll | Verified at each width | Breakpoints exist at 900 and 680; not verified visually in this review | `styles.css:790`, `:800` | QA visual pass |
| SEC-1 | No unauthenticated public surface | Loopback only, CORS allowlist, actuator internal | Not enforced | Section 8.1 | C1 |
| SEC-2 | Supported framework and base images | A supported line with security patches | Spring Boot 3.4.5, OSS support ended 2025-12-31 | `backend/pom.xml:10`; endoflife.date/spring-boot | C4 |
| SEC-3 | Least-privilege DB role | App role can read/write its tables, not own the cluster | App connects as the Compose `POSTGRES_USER`, the owner | `docker-compose.yml:7` to `:9`; `application.yml:9` to `:11` | C4 |
| SEC-4 | Bounded input and cost | Size limits, rate limits, LLM budget | None | `ApiControllers.java`, no filter | C6 |
| PRIV-1 | No question text in INFO logs | Hash or length only; full text behind debug | Full question logged | `AnswerService.java:71` | C7 |
| PRIV-2 | Defined retention and deletion | Documented, enforced, with an operator command | None | `eval_runs` insert only, `reports/` grows | C7 |
| OBS-1 | Request count, latency, ingest and eval counters | Present and labelled | Present | `reports/metrics-sample.txt` | No error counter, no SLO alert |
| OBS-2 | Actuator details not public | Health only, no details | Details always, proxied | `application.yml:50`; `nginx.conf:22` | C1 |
| REPRO-1 | Reproducible build | Lockfiles, wrapper, pinned images | npm lock present; no Maven wrapper; floating image tags | `frontend/package-lock.json`, Dockerfiles | C10 |
| TEST-1 | Core data path covered by integration tests | Ingest, retrieval, ask, eval against real Postgres | Unit tests only | `backend/src/test`, `reports/backend-tests.log` | C3 |

## 10. Design system and component reuse

### 10.1 Gate state

At the time the shipped UI was built there was no `design/README.md`, no `design/spec.md`, no token file and no record
of three directions. The UI was built directly in code. A concurrent Designer pass has since started
`design/research/` and `design/mockups/`, but it has not produced the gate artifacts or a direction pick. The
original design-gate failure stands, independent of whether the result looks good.

The current surface is competent but generic: a near-black slate background, a cyan accent, two radial glows, and
gradient cards (`frontend/src/styles.css:1` to `:19`, `:32` to `:35`, `:174`). It reads as a default developer
dashboard. It does not express a chosen brand or an editorial point of view. Calling it "the design" would make the
default permanent.

### 10.2 What exists and can be reused

| Element | Location | Assessment |
|---|---|---|
| Colour tokens | `styles.css:1` to `:19` | Good start: one source of variables. Needs a contrast pass and a light-theme decision |
| Type scale | `styles.css:37` to `:40`, component sizes | System font, reasonable hierarchy. Not documented as a scale |
| Spacing and radius | `--radius: 16px`, local values | Inconsistent: 7, 8, 9, 10, 13, 16 px radii appear |
| `Card`, `Button`, `Badge`, `Stat`, `Spinner`, `ErrorNote` | `frontend/src/components/ui.tsx:3` to `:74` | Small, reusable primitives. Keep and formalize |
| Focus treatment | `styles.css:335` to `:342` | Present. Use `:focus-visible` consistently |
| Responsive breakpoints | `styles.css:790`, `:800` | Two breakpoints. Need a 360 px visual pass |
| Motion | `styles.css:177` to `:189`, `:277` to `:296` | No reduced-motion guard. Add one |

### 10.3 Required Designer deliverables before more UI

1. `design/README.md`: users, jobs, flow for ask, inspect citations, run eval, inspect corpus, and error states.
2. `design/spec.md`: tokens for colour, type, space, radius, elevation and motion, with contrast pairs.
3. Three materially different directions of the same content, per the D3 discovery budget, recorded with references.
4. A component inventory mapped to the six existing primitives, with states: default, hover, focus, active, disabled,
   loading, empty, error.
5. Responsive and accessibility targets: 360, 768, 1280 px; WCAG 2.2 AA; keyboard map; reduced motion.
6. A light/dark decision. One theme is acceptable if it is a decision, not an accident.

### 10.4 Reuse rules for engineering

- No raw colour values outside the token block.
- No new radius, shadow or spacing value without a token.
- Every new component goes into `frontend/src/components/ui.tsx` or a documented sibling, not into a page file.
- Every async action has loading, empty, error and success states.
- No UI change to a new screen before the Designer gate. A token or contrast fix to the existing screen is allowed
  as remediation under C8.

## 11. Risks and pre-mortem

| # | Six-month failure | Leading indicator | Mitigation | Owner |
|---|---|---|---|---|
| R1 | A public demo link is shared; anyone can trigger ingest and eval, and LLM spend runs | Port reachable from a non-loopback address; unknown requests in logs | Enforce C1 before any link is shared | Engineer and System Designer |
| R2 | A reviewer challenges the faithfulness claim because the verifier is lexical and the gold set is self-authored | Questions about metric validity; LLM mode numbers differ sharply | Label the metric as a proxy in UI and report; add an NLI or human spot-check before marketing it | QA and PM |
| R3 | A Spring Boot 3.4 CVE has no patch because the line is out of OSS support | Dependency scanner alert | Upgrade to a supported line, C4 | Engineer |
| R4 | The corpus grows and recall or latency degrades without anyone noticing | Chunk count, p95, recall trend | Load and recall budget, regression threshold | QA and RM |
| R5 | Tenant support is added by patching one query and missing the other | A cross-tenant test fails or is absent | Tenant argument in the repository contract, RLS, two-tenant regression test | Engineer and System Designer |

## 12. Conditions before Phase 1 is done

These map to findings in `pm/architecture-review-001.md`.

| ID | Condition | Severity | Owner | Evidence of closure |
|---|---|---|---|---|
| C1 | Enforce the local boundary: bind loopback, CORS allowlist, actuator internal, no public tunnel | High | Engineer | Compose config shows `127.0.0.1`; a preflight from another origin is rejected; `/actuator` is not served on :3000 |
| C2 | Readiness means data-ready: fail startup or report DOWN if startup ingest fails when enabled | High | Engineer | Integration test with a missing corpus; health check reflects it |
| C3 | Add integration tests for ingest, retrieval, ask and eval against real Postgres, contract tests for every endpoint, and one automated browser smoke test; run them in CI | High | Engineer and QA | A CI run on the commit, with the database service |
| C4 | Move to a supported Spring Boot line and a least-privilege database role | High | Engineer | `pom.xml` on a supported line; app role is not the owner |
| C5 | Record embedding model and dimension; re-embed when either changes; refuse a mismatch | Medium | Engineer | Test: change model name, ingest re-embeds; dimension mismatch fails loudly |
| C6 | Validate `question` and `topK`; echo the effective topK in the eval report | Medium | Engineer | Contract test for 0, 21, 1000 and a 3000-character question |
| C7 | Stop logging question text at INFO; define retention and deletion for eval runs and reports | Medium | Engineer and PM | Log capture test; documented retention command |
| C8 | Accessibility pass: contrast, reduced motion, keyboard, table semantics; keep the existing screen | Medium | Designer and Engineer | Axe run and a manual keyboard pass; contrast ratios recorded |
| C9 | Designer gate: `design/README.md`, tokens, three directions, component inventory, or a written decision to freeze the current UI | Medium | Designer | Artifact in `design/` |
| C10 | Repository hygiene: remove the tracked `.pyc`, add a Maven wrapper, pin image tags or digests, add a security-header baseline | Low | Engineer | `git ls-files` clean of build output; reproducible build note |
| C11 | Make eval bounded: async job or a total time budget below the proxy timeout, with a clear 504 path | Medium | Engineer | Contract test for slow mode; no orphaned 500 |

Phase 1 can be called done when C1 to C9 are closed and C10 and C11 are either closed or accepted in writing by the
human with a date. "Accepted" means a named residual risk, not an untracked TODO.

## 13. Open questions

| ID | Question | Why it changes the design | Owner | Needed by |
|---|---|---|---|---|
| Q1 | Is Phase 1 local-only, or will a public link be shared? | Public changes auth from a non-goal to a blocker | Human | Before any share |
| Q2 | Who is the user: a reviewer, a real evaluation team, or a future tenant? | Sets the accessibility bar, auth and retention | Human and PM | Phase 2 kickoff |
| Q3 | Where will it run: laptop, agency VPS, or managed cloud? | Deployment, TLS, backups and monitoring | Human and RM | Phase 2 kickoff |
| Q4 | Which LLM provider, if any, and what data residency applies? | Egress, key management, cost, latency | Human | Before LLM mode is enabled |
| Q5 | Will the corpus stay CC0 seed data or accept uploads? | Upload requires injection defence, malware scanning and tenancy | Human and PM | Phase 2 |
| Q6 | Is the faithfulness metric allowed to be described as faithfulness in public copy? | Truth in reporting; QA and marketing | Human and QA | Before publishing |
| Q7 | What retention is required for questions and reports? | Schema, deletion API and disk capacity | Human | Before external users |
| Q8 | When does multi-tenancy start? | Tenant columns are hard to add after real data | Human and PM | Phase 2 design |
| Q9 | Who picks the design direction, and when? | No new UI should ship before the gate | Human and Designer | Before the next UI change |
| Q10 | What is the Phase 2 budget class? | A tenancy and auth change is not a T1 fix | RM | Phase 2 admission |

## 14. Revisit triggers

Revisit this ADR when any of these becomes true:

- Any non-loopback access, public link, tunnel or shared host.
- A second user, tenant, or corpus owner appears.
- Document upload, PDF or OCR ingestion is proposed.
- The embedding model or dimension changes, or a second embedding provider is added.
- LLM mode is enabled for anyone outside the operator, or an LLM key is stored on a server.
- The corpus exceeds 100 documents or 5,000 chunks, or ask p95 exceeds 500 ms.
- The gold set changes, or a public claim depends on a metric whose definition changes.
- Spring Boot, PostgreSQL, pgvector, Node or nginx reaches end of support.
- A security finding, CVE, data exposure or cost incident occurs.
- Phase 2 starts, or the deliverable is reclassified as a prototype.
- The Designer gate produces a direction that changes the information architecture.

## 15. Consequences

**Positive**

- The repository keeps a stack that a single developer can run, debug and reproduce.
- One database gives transactional ingest and two retrieval modes without a second system to operate.
- The extractive default makes the verifier and the evaluation real without a paid key.
- The code is modular enough to add tenancy at the repository boundary if that boundary is designed now.

**Negative**

- Java plus a Python service plus a React build is more surface than the problem strictly needs.
- The 384-dimensional hash embedder is a lexical baseline. It is honest, but it will not impress anyone as a
  semantic system, and it must not be described as a neural embedding model.
- Compose is a local topology. It is not a production orchestrator, and Phase 2 will need a real deployment path.

**Residual risk accepted for Phase 1 only**

- No authentication, no tenancy, no rate limit, no audit identity.
- Lexical entailment instead of NLI.
- A self-authored, document-level gold set.
- A single-host, single-instance deployment with no backup or restore drill.

## 16. Evidence and sources

| Level | Meaning |
|---|---|
| E0 | Assertion or opinion |
| E1 | Reasoned argument, no external check |
| E2 | Supported by standards, literature or documented prior art |
| E3 | Measured in a prototype or experiment, method and data recorded |
| E4 | Reproduced under adversarial or fault-injected conditions, independently reviewed |
| E5 | Formally specified and checked for a defined property |
| E6 | Observed in production at relevant scale |

| Claim | Level | Source |
|---|---|---|
| The stack is Spring Boot 3.4.5, Java 21, React 19, Vite 6, PostgreSQL 16 with pgvector | E3 | `backend/pom.xml`, `frontend/package.json`, `docker-compose.yml`, lockfile |
| 24 unit tests pass | E3 | `reports/backend-tests.log`, one captured run on 2026-12-05 |
| Frontend production build passes at 238.71 kB JS and 10.41 kB CSS | E3 | `reports/frontend-build.log` |
| 42 asks averaged 26.2 ms with a 93 ms maximum | E3 | `reports/metrics-sample.txt`: sum 1.099 s over 42 |
| 20 gold questions scored 100% recall, 95% citation recall, 100% faithfulness | E3 | `reports/eval-01fe9756...md`, single run, extractive mode |
| Spring Boot 3.4 OSS support ended 2025-12-31 | E2 | endoflife.date/spring-boot, retrieved 2026-12-05 |
| pgvector HNSW with cosine distance is appropriate for this corpus size | E2 | pgvector documentation, plus the working stack |
| RRF avoids calibrating incomparable lexical and cosine scores | E2 | Cormack et al., reciprocal rank fusion; implementation at `HybridRanker.java:24` to `:58` |
| The lexical verifier is not an entailment model | E3 | `CitationVerifier.java:17` to `:22`; README limitation statement |
| The local boundary is not enforced | E3 | `docker-compose.yml:11`, `:26`, `:54`, `:72`; `WebConfig.java:11`; `nginx.conf:22`; `application.yml:50` |
| No integration test touches PostgreSQL or the HTTP layer | E3 | `backend/src/test` contains six unit classes; no Testcontainers or MockMvc |
| The design gate is absent for the shipped UI | E3 | Commit `9471816` has no `design/` directory. A concurrent uncommitted `design/` pass now has research and mockups, but no `README.md` or spec |

Unverified in this review: cold-start ingest timing, LLM-mode latency and failure behaviour, concurrent ask load,
p95, backup and restore, and visual behaviour at 360 px. These are QA work, listed in
`pm/testability-note-001.md`.

## 17. Handoff

| Need | To | Artifact |
|---|---|---|
| Work packages for C1 to C11 | PM | this ADR plus `pm/architecture-review-001.md` |
| Test plan and evidence | QA | `pm/testability-note-001.md` |
| UX flow, tokens, three directions, accessibility spec | Designer | section 10, then `design/README.md` and `design/spec.md` |
| Implementation of the conditions | Engineer | condition table, section 12 |
| Budget class and capacity for the fixes | RM | tier 2, review budget T3, fix work likely T2 |
