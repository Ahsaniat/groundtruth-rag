# Testability note 001: GroundTruth Phase 1

| Field | Value |
|---|---|
| Date | 2026-12-05 |
| Author | System Designer |
| For | QA, PM and Engineer |
| Status | Proposal for QA review, not a QA sign-off |
| Reference | `pm/adr-001-groundtruth.md`, `pm/architecture-review-001.md` |

## 1. Purpose and verdict

This note asks one question: can every Phase 1 acceptance criterion be tested, with evidence, by someone other than
the author?

Verdict: **the unit-level logic is testable and already tested. The product-level behaviour is mostly testable but
not currently tested.** Every acceptance criterion in `docs/PHASE1-PLAN.md:26` to `:36` can be expressed as an
automated check. The missing pieces are the fixtures, the integration harness and the CI wiring.

A second verdict matters for the gate: the UI cannot receive an accessibility sign-off until the Designer produces
the design gate artifacts. There is no written target to test against. QA can test the current screen for WCAG 2.2 AA
defects, but it cannot certify a design system that does not exist.

## 2. What exists today

| Layer | Tests in repo | Tool | Gap |
|---|---|---|---|
| Text helpers | 4 | JUnit 5, AssertJ | None material |
| Chunking | 4 | JUnit 5 | No test for front-matter, tables, code fences or non-English |
| Hash embeddings | 4 | JUnit 5 | No HTTP adapter test |
| RRF and rerank | 3 | JUnit 5 | No tie-break or empty-list test |
| Verifier | 6 | JUnit 5 | Good case coverage: supported, hallucinated, uncited, wrong number, wrong chunk, empty |
| Extractive answerer | 3 | JUnit 5 | No numeric-question or definitional-question test |
| HTTP and database | 0 | none | The main gap |
| Frontend | 0 | none | No component, browser or accessibility test |
| End to end | Manual script | bash, curl, python | Not run on change; requires a live stack |
| CI | 0 | none | Nothing is enforced |

Evidence: `backend/src/test/java/dev/softwarefarm/groundtruth`, `reports/backend-tests.log` (24 tests),
`frontend/package.json:6` to `:10`, `scripts/smoke-test.sh`.

## 3. Test strategy

### 3.1 Layers

| Layer | Scope | Tool | Runs where |
|---|---|---|---|
| L1 unit | Pure functions and ranking | JUnit 5 | Every push, no network |
| L2 integration | Flyway, repositories, retrieval SQL, ingest transaction | JUnit 5 plus Testcontainers `pgvector/pgvector:pg16` | Every push, container runtime |
| L3 contract | Controllers, validation, errors, content types, CORS | Spring Boot test plus MockMvc | Every push |
| L4 browser | Dashboard flows, keyboard, download, responsive | Playwright | Every push or nightly |
| L5 acceptance | The published smoke path on a clean volume | `docker compose` plus `scripts/smoke-test.sh` | Release candidate |
| L6 non-functional | Latency, concurrency, fault injection, accessibility | k6 or `hey`, axe, manual keyboard and screen reader | Release candidate and before any public link |

### 3.2 Test environment

- A clean volume for acceptance. A dirty volume hides migration and startup defects.
- Compose defaults: extractive answerer, HTTP embedding mode, 10 documents, 24 chunks.
- A second profile with `ANSWER_MODE=llm` against a stub OpenAI-compatible server, never a paid provider, for timeout
  and fallback tests.
- Fixed ports or an ephemeral port map to avoid collisions with a developer stack.
- No production secrets. A test database password is fine; it is not a secret.
- Deterministic corpus: the seed `corpus/*.md` plus `corpus/gold-questions.jsonl`. Do not regenerate between runs.

### 3.3 Fixtures

| Fixture | Purpose |
|---|---|
| Clean seed corpus | The happy path and the published numbers |
| A document with a known unique phrase and a number | Retrieval, verifier number check, citation anchor |
| An empty corpus directory | Startup failure and readiness |
| A corpus with one unreadable file | Partial failure and transaction behaviour |
| Two documents with overlapping terms | Ranking order and tie-break stability |
| A gold question with no supporting document | The "no evidence" answer path |
| q15, the known citation miss | A regression marker that must stay visible |
| A stub embedding endpoint that returns the wrong dimension | Fail-loud test |
| A stub LLM that times out, returns malformed JSON, and cites an unknown id | LLM fallback and verifier paths |

The q15 case is real: "What does retrieval recall at k measure?" retrieved the right document but the extractive
answerer cited a different document. The last report records it at `reports/eval-01fe9756...md:36`. QA should keep
this visible as a known miss, not turn it green by changing the gold set.

## 4. Acceptance criteria and test IDs

### 4.1 Ingest and corpus

| ID | Test | Expected |
|---|---|---|
| ING-01 | Clean start with `INGEST_ON_STARTUP=true` | 10 documents, 24 chunks, last run recorded |
| ING-02 | Second ingest, unchanged files | `skipped=10`, `chunksWritten=0`, no duplicate rows |
| ING-03 | Change one document's text and re-ingest | One document updated, its chunks replaced, other documents untouched, document UUID stable |
| ING-04 | Delete a document file and re-ingest | Current behaviour is not specified; QA must record it and PM must decide whether stale documents are deleted |
| ING-05 | Missing corpus directory | Startup fails or readiness is DOWN with a clear reason, no half-ingested state |
| ING-06 | Embedding endpoint returns 500 | Ingest fails loudly; existing documents remain readable |
| ING-07 | Embedding endpoint returns the wrong dimension | Ingest fails with a dimension error, not a database cast error |
| ING-08 | Chunk ordinals | Contiguous from 0, no gaps, deterministic across two runs |
| ING-09 | Transaction rollback | Force a chunk insert failure; the document is not left with partial chunks |

ING-05 is a current defect, see F2 in the review. ING-07 and ING-09 require the C5 work.

### 4.2 Retrieval

| ID | Test | Expected |
|---|---|---|
| RET-01 | Demo question | Top chunk comes from `vector-databases-pgvector` |
| RET-02 | Stopword-only question | Lexical list may be empty; dense path still returns or the response is a clean empty answer, never a 500 |
| RET-03 | Same question twice | Same chunk order and scores |
| RET-04 | topK 1, 6, 20 | Exactly min(k, candidate count) chunks, no duplicates |
| RET-05 | Rank explanation | Each chunk carries vector rank, lexical rank, fused and rerank scores |
| RET-06 | Fusion sanity | A chunk in both lists outranks a chunk in one list when coverage is equal |
| RET-07 | SQL plan | The vector query uses the HNSW index at the seed size; record the plan, do not assert the planner forever |

### 4.3 Answer and verification

| ID | Test | Expected |
|---|---|---|
| ANS-01 | Demo question | Answer contains HNSW, at least one citation, verifier all supported |
| ANS-02 | No evidence | Stable "no supporting passages" response, empty citations, faithfulness 0, no 500 |
| ANS-03 | Uncited sentence | `supported=false`, note "no citation" |
| ANS-04 | Citation to a chunk outside the retrieved set | `supported=false`, note "not in the retrieved evidence" |
| ANS-05 | Number not in the cited chunk | `supported=false`, note "number not present" |
| ANS-06 | Weak lexical support | `supported=false` below 0.65 |
| ANS-07 | LLM mode, valid answer with ids | Sentences cite the ids; verifier runs on the same evidence |
| ANS-08 | LLM mode, malformed or empty answer | Fallback to extractive or a clean error; no unhandled 500 |
| ANS-09 | LLM mode, unknown chunk id | Verifier flags it; the citation list does not invent a chunk |
| ANS-10 | Latency field | Non-negative, matches the server-side timer within a tolerance |

ANS-03 to ANS-06 already exist as unit tests. The integration versions prove the wiring, not the logic.

### 4.4 Evaluation

| ID | Test | Expected |
|---|---|---|
| EVA-01 | Run the gold set, extractive | 20 questions, metrics in 0 to 1, one stored run, Markdown and JSON files exist |
| EVA-02 | Report content | Header has run id, UTC time, effective k, 20 questions; per-question table has 20 rows |
| EVA-03 | `topK=1000` | Effective `topK` is 20 in metrics and report, not 1000 |
| EVA-04 | `topK=0` or negative | Effective k is 1, or a 400 if the contract chooses strict rejection; the contract must be one of these, not both |
| EVA-05 | Unknown run id | 404 with the error envelope |
| EVA-06 | Report endpoint | `Content-Type: text/markdown`, body equals the stored Markdown |
| EVA-07 | Known miss q15 | Report shows citation miss; the run is not "fixed" by editing the gold set |
| EVA-08 | LLM mode, slow stub | No 504; job id or a clean bounded failure |
| EVA-09 | Read-only reports directory | Run is stored as failed or the API returns a clear error; no orphaned "complete" row |
| EVA-10 | Two runs | History lists newest first, limit 20, metrics readable |

EVA-03 and EVA-04 are current defects, see F5 in the review.

### 4.5 HTTP contract and errors

| ID | Test | Expected |
|---|---|---|
| API-01 | `GET /api/meta` | All fields present, counts match the database |
| API-02 | `POST /api/ask` with blank question | 400 `invalid_request` |
| API-03 | `POST /api/ask` with a 3000-character question | 400 after C6; currently likely 200 or a proxy error |
| API-04 | Malformed JSON | 400, no stack trace |
| API-05 | Invalid UUID path | 400, no stack trace |
| API-06 | Unknown path | 404/405 as Spring defines; record it |
| API-07 | Error body | `{error, message}`, no filesystem path, no SQL, no stack |
| API-08 | Content type | JSON endpoints return `application/json`; report returns `text/markdown` |
| API-09 | CORS preflight from `http://localhost:3000` | Allowed |
| API-10 | CORS preflight from an unrelated origin | Rejected after C1 |
| API-11 | Actuator through the web port | Not reachable after C1 |
| API-12 | Request size | A body above the cap returns 413, not a timeout |

### 4.6 UI, accessibility and responsive

| ID | Test | Expected |
|---|---|---|
| UI-01 | Load dashboard with API up | Header shows counts, embedding model and answer mode; no console errors |
| UI-02 | Ask the demo question | Answer appears, citations are numbered, flags are visible |
| UI-03 | Click a citation chip | Page moves to the matching citation item |
| UI-04 | Run evaluation | Metrics, per-question table and download link appear |
| UI-05 | Download report | Markdown file opens and contains the same run id |
| UI-06 | API down | A readable error, not a blank page |
| UI-07 | Keyboard only | Every control reachable, focus visible, no trap, details open with Enter or Space |
| UI-08 | 360 px width | One column, no page-level horizontal scroll; the eval table scrolls inside its container |
| UI-09 | 768 px and 1280 px | No overlap, no clipped labels |
| UI-10 | Axe scan | Zero serious or critical violations after C8 |
| UI-11 | Contrast | All normal text at least 4.5:1; large text at least 3:1 |
| UI-12 | Reduced motion | `prefers-reduced-motion: reduce` disables the card rise, spinner rotation and smooth scroll |
| UI-13 | Screen reader names | Buttons, selects, tables and the live answer region have usable names |
| UI-14 | Zoom 200% | No loss of content or function |

UI-10 to UI-12 are expected to fail today. That is the point of the test.

### 4.7 Security and boundary

| ID | Test | Expected |
|---|---|---|
| SEC-01 | Compose port bindings | Every host port is `127.0.0.1` after C1 |
| SEC-02 | CORS | Only the configured dashboard origin is allowed |
| SEC-03 | Actuator | Health is reachable internally; details and Prometheus are not on the public web port |
| SEC-04 | Container user | API process is not root |
| SEC-05 | Headers | `nosniff`, `Referrer-Policy`, CSP and frame ancestors present |
| SEC-06 | Rate limit | Repeated ingest and eval calls are bounded after C6 or C11 |
| SEC-07 | Secret scan | No API key or real password in the tracked tree |
| SEC-08 | Prompt injection fixture | A malicious corpus line does not become an instruction; the verifier still flags unsupported output. Phase 1 corpus is trusted, so this is a guard for Phase 2 |

## 5. Non-functional test plan

| ID | Test | Method | Pass condition |
|---|---|---|---|
| PERF-01 | Ask latency | 10 concurrent clients, 100 requests, warm stack | p95 at most 500 ms, error rate 0 |
| PERF-02 | Eval, extractive | One run on a warm stack | Completes under 60 s |
| PERF-03 | Eval, LLM mode | Stub with 5 s per call | Job accepted, progress visible, no proxy 504 |
| PERF-04 | Ingest, cold | Clean volume, 10 documents | Under 60 s on the agency host; record the number |
| PERF-05 | Ingest, unchanged | Second run | Under 5 s, zero chunks written |
| RES-01 | Database down | Stop `db`, ask | 503 with a safe message, no hang beyond the client timeout |
| RES-02 | Embedding down | Stop `embedding`, ask | 503 with a safe message; ingest fails loudly |
| RES-03 | Startup ingest failure | Empty corpus | Not ready, clear reason |
| RES-04 | Disk full | Read-only reports mount | Eval run fails cleanly, no corrupt report |
| RES-05 | Restart | `docker compose restart api` | Data survives, health returns, no duplicate ingest |

No load test exists today. The only latency evidence is 42 asks, mean 26.2 ms, max 93 ms
(`reports/metrics-sample.txt`). That is a useful smoke number, not a capacity claim.

## 6. Test data and reproducibility

- Pin the corpus and gold set by commit. A metric is only comparable when both are fixed.
- Record the effective `topK`, embedding model, answer mode and corpus hash with every eval run.
- Run acceptance on a clean volume for a release candidate, then on a dirty volume to prove idempotency.
- Keep the raw outputs in `reports/` or a QA evidence folder. A screenshot is not a substitute for the JSON.
- The known miss q15 stays in the gold set. A regression harness that hides its own miss is not a harness.

## 7. Entry and exit criteria for QA

**Entry**

- The ADR is accepted with conditions and the review is available.
- A fix build is named by commit.
- The environment is reproducible from the README or the CI configuration.
- QA has the effective contract: validation limits, error codes, topK semantics and retention.
- The Designer gate artifact exists, or the human has accepted that the current UI is frozen for Phase 1.

**Exit for a Phase 1 GO**

- All High findings in `pm/architecture-review-001.md` are closed with evidence.
- Every acceptance criterion in `docs/PHASE1-PLAN.md:26` to `:36` has a test result, not only a manual observation.
- The known miss q15 is visible in the latest report and understood.
- Accessibility has an axe result and a manual keyboard result against the current screen.
- The boundary tests pass on the exact release candidate.
- The evidence set is attached to the QA report: test log, build log, eval JSON and Markdown, screenshots at 360 and
  1280, axe output, and the compose configuration.

If the boundary is not enforced, QA should return NO-GO even if every functional test passes. A working unauthenticated
service on a shared network is a security finding, not a feature gap.

## 8. Bugs QA is likely to find

These are predictions from static review, not confirmed defects. Each has a test above.

| Prediction | Why | Test |
|---|---|---|
| Eval report k and actual retrieval k disagree | `EvalService.java:51`, `:66`; `RetrievalService.java:30` | EVA-03 |
| Healthy stack with zero documents after a bad corpus path | `StartupIngestRunner.java:26` | ING-05, RES-03 |
| CORS preflight from any origin succeeds | `WebConfig.java:11` | API-10 |
| `/actuator/prometheus` is reachable on port 3000 | `nginx.conf:22` | API-11, SEC-03 |
| A 3000-character question is accepted or fails at the proxy, not with a clear 400 | `ApiControllers.java:43` | API-03 |
| Question text appears in the API log | `AnswerService.java:71` | Log capture test |
| Small metadata text fails contrast | `styles.css:11`, `:466` | UI-11 |
| Reduced motion does nothing | `styles.css:177`, `:277` | UI-12 |
| A model change does not re-embed | `IngestService.java:94` | ING-03 extension with a new model name |
| LLM eval returns 504 on a slow provider | `EvalService.java:54`; `nginx.conf:19` | EVA-08 |

## 9. What is not testable yet

| Item | Blocker | Owner |
|---|---|---|
| Design-system conformance | No `design/README.md` or token spec; research and mockups are not a spec | Designer |
| Accessibility sign-off | No written target; current contrast and motion defects | Designer and Engineer |
| Multi-tenant isolation | Feature does not exist | Phase 2 design |
| Production SLO | No deployment, no load test, no monitoring window | RM and Engineer |
| Backup and restore | No procedure | Engineer and PM |
| Prompt-injection resistance | Trusted corpus only; no upload | Phase 2 security design |
| LLM answer quality | No paid provider in the Phase 1 budget | Human decision |

## 10. Suggested first QA pass

1. Clean volume, `docker compose up -d --build`, run `bash scripts/smoke-test.sh`. Record the result.
2. Re-run with a missing corpus directory and confirm what "healthy" means.
3. Run the contract tests that do not exist yet, starting with EVA-03, API-03 and API-10.
4. Open the dashboard at 360 px and 1280 px. Run axe. Tab through every control.
5. Stop the database and the embedding service in turn. Confirm the error is clear and bounded.
6. Read the latest eval report, including q15. Confirm the report's k matches the request.
7. Write the QA report with a GO, CONDITIONAL GO or NO-GO. If the boundary is still open, NO-GO with F1 as the reason.
