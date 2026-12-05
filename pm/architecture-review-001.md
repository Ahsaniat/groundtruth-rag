# Architecture review 001: GroundTruth Phase 1

| Field | Value |
|---|---|
| Date | 2026-12-05 |
| Reviewer | System Designer |
| Commit reviewed | `9471816` on `main` |
| Scope | Read-only review of the tracked tree, architecture, data path, security boundary, tests and UI baseline |
| Authority | This review is not a QA sign-off or an Inspector audit. It is the design gate evidence for `pm/adr-001-groundtruth.md` |
| Recommendation | **Conditional NO-GO for "Phase 1 done". GO for continued use as a local, single-operator demo.** |

## 1. Verdict

The core is sound. The repository is a real project, not a dressed-up demo: a Spring Boot API, one PostgreSQL with
both retrieval indexes, an honest extractive baseline, a deterministic verifier, a fixed gold set, and captured
evidence. The code is readable, parameterised and modular. A reviewer can follow a question from HTTP to SQL to
sentence support.

The release discipline is not sound. The build has no integration test against its database or HTTP layer, no CI, an
unpatched framework line, an unenforced security boundary that the documentation describes as if it were enforced,
and a design gate that never happened. The measured claims are real but come from one run, in one mode, on one host.

The correct response is not a rewrite. It is a short hardening pass with a named gate. Conditions C1 to C11 in the
ADR are that pass.

## 2. What is sound

| Area | Evidence | Why it holds |
|---|---|---|
| Module boundaries | `backend/src/main/java/dev/softwarefarm/groundtruth/{ingest,retrieval,answer,verify,eval,db,web}` | Each capability has one package. No cyclic dependency between ingest and retrieval. |
| Parameterised SQL | `ChunkRepository.java:59` to `:76`, `:78` to `:106`, `:108` to `:123`; `DocumentRepository.java:31` to `:88` | User text reaches SQL only through `?` placeholders. The vector is a literal built from floats, not a string from the user. |
| Transactional document replace | `IngestService.java:122` to `:126` | Upsert, delete and insert are one transaction per document. A failed chunk insert cannot leave a half-document. |
| Idempotent ingest | `IngestService.java:94` to `:101` | SHA-256 of file content; unchanged files are skipped. `reports/demo-ingest.json` shows 10 skipped, 0 written. |
| Deterministic chunk identity | `IngestService.java:113` to `:114` | Chunk ids are derived from slug and ordinal, so citations survive re-ingest while chunking is stable. |
| Retrieval fusion | `HybridRanker.java:24` to `:58`; `RetrievalService.java:28` to `:40` | RRF avoids comparing incomparable lexical and cosine scores. The rerank features are named and inspectable. |
| Verifier design | `CitationVerifier.java:45` to `:91` | It checks citation presence, evidence membership, lexical support and number presence. The limitation is stated at `:17` to `:22`, not hidden. |
| Failure visibility | `AnswerService.java:79` to `:89`; `ExtractiveAnswerer.java:18` to `:26` | An LLM failure falls back to the extractive answerer and logs a warning. Unsupported sentences are returned and flagged, not dropped. |
| Error envelope | `ApiExceptionHandler.java:17` to `:41` | Consistent `{error, message}` shape, no stack trace to the client. |
| Frontend typing | `frontend/src/api.ts:1` to `:45`; `frontend/src/types.ts:1` to `:135`; `frontend/tsconfig.json:14` | The client mirrors the response records and the build runs `tsc --noEmit`. |
| UI states | `AskPanel.tsx:15` to `:27`, `:76` to `:80`; `EvalPanel.tsx:20` to `:32`; `ui.tsx:59` to `:74` | Loading, error and empty states exist. The answer region uses `aria-live`. |
| Container hardening | `backend/Dockerfile:18`; `docker-compose.yml:14` to `:18`, `:27` to `:31`, `:62` to `:67` | API runs non-root. Health checks and ordered startup exist. |
| Operational evidence | `reports/backend-tests.log`, `reports/frontend-build.log`, `reports/smoke-test.log`, `reports/metrics-sample.txt` | The claims are backed by captured output, not only prose. |
| Honest limitations | `README.md:99` to `:117`, `README.md:281` to `:283`; `docs/BUILD-AND-OPS.md:69` to `:74` | The README names the one citation miss, the document-level recall limit and the unauthenticated Phase 1 boundary. |

This is a good base to harden. The findings below are about whether it can be called a product, not whether the idea
works.

## 3. Findings

Severity: Critical means stop and contain; High means release-blocking for product status; Medium means fix before
external use or the next phase; Low means hygiene.

| ID | Severity | Finding | Evidence |
|---|---|---|---|
| F1 | High | The local trust boundary is documented but not enforced | `docker-compose.yml:11`, `:26`, `:54`, `:72`; `WebConfig.java:11`; `nginx.conf:22`; `application.yml:50` |
| F2 | High | A failed startup ingest is swallowed, so "healthy" can mean an empty corpus | `StartupIngestRunner.java:26` to `:30`; `docker-compose.yml:62` to `:67` |
| F3 | High | No integration, contract or browser tests, and no CI | `backend/src/test` six unit classes; `frontend/package.json:6` to `:10`; no workflow file |
| F4 | High | Spring Boot 3.4.5 is past open-source support | `backend/pom.xml:10`; endoflife.date/spring-boot |
| F5 | Medium | Eval `topK` is unvalidated; the report can name a different k than retrieval used | `EvalService.java:51`, `:66`; `RetrievalService.java:30` |
| F6 | Medium | Ingest idempotency ignores the embedding model and dimension | `IngestService.java:94` to `:108`; `V1__init.sql:3` to `:25` |
| F7 | Medium | A synchronous LLM-mode eval can exceed the 120 s proxy timeout | `EvalService.java:54` to `:64`; `LlmAnswerer.java:65`; `nginx.conf:19` |
| F8 | Medium | Full questions are logged at INFO; no retention or deletion path | `AnswerService.java:71` to `:73`; `logback-spring.xml:3` to `:11`; `EvalService.java:139` to `:145` |
| F9 | Medium | Accessibility gaps: low-contrast small text, no reduced-motion guard, single theme | `styles.css:11`, `:466`, `:480`, `:518`, `:581`, `:588`, `:177` to `:189`, `:277` to `:296` |
| F10 | Medium | The Designer gate is absent for the shipped UI; the result is a generic dark developer dashboard | commit `9471816` has no `design/` tree; `styles.css:1` to `:19`, `:32` to `:35`, `:174` |
| F11 | Medium | API input and error hygiene: no question size limit, filesystem paths can reach the client | `ApiControllers.java:43`; `ApiExceptionHandler.java:30` to `:34`; `IngestService.java:66`, `:78` |
| F12 | Low | Build reproducibility is partial: no Maven wrapper, floating image tags, tracked bytecode | `backend/Dockerfile:2`, `:10`; `frontend/Dockerfile:1`, `:8`; `embedding-service/Dockerfile:1`; tracked `.pyc`; `.gitignore:1` to `:7` |
| F13 | Low | Local database credentials are committed defaults and the app connects as the database owner | `docker-compose.yml:7` to `:9`; `application.yml:9` to `:11` |
| F14 | Low | Security headers are minimal: no CSP, frame ancestors or permissions policy | `nginx.conf:11` to `:12` |
| F15 | Low | A failed report file write leaves a database row and a 500 response, with no run status | `EvalService.java:72` to `:78`; `V1__init.sql:38` to `:44` |
| F16 | Low | Dead code and an unbounded report directory | `ChunkRepository.java:108` to `:123` is unused; `EvalService.java:139` to `:145` |

## 4. Findings in detail

### F1. The local boundary is documented, not enforced (High)

Evidence:

- Compose publishes all four services with a bare host port: `"5433:5432"`, `"8090:8080"`, `"8080:8080"`, `"3000:80"`
  (`docker-compose.yml:10` to `:11`, `:25` to `:26`, `:53` to `:54`, `:71` to `:72`). Docker binds these to all host
  interfaces, not loopback.
- CORS allows any origin for `/api/**` (`WebConfig.java:10` to `:14`).
- nginx proxies `/actuator/` to the API (`nginx.conf:22` to `:25`), and health details are always shown
  (`application.yml:45` to `:52`).
- The ops note says the services "are only exposed on localhost ports" (`docs/BUILD-AND-OPS.md:69` to `:74`). That
  sentence is false on a default Linux Compose install.

Impact: on a shared network or a tunnelled host, any client can call `/api/ingest` and `/api/eval/run`, read corpus
content, and trigger LLM spend when a key is configured. This is the highest-risk gap because it turns an accepted
Phase 1 non-goal into an actual exposure.

Owner: Engineer. Design owner: System Designer.

Fix:

1. Change every published port to `127.0.0.1:<host>:<container>`.
2. Replace the CORS pattern with an explicit origin from config, default `http://localhost:3000` and `http://localhost:5173`.
3. Stop proxying `/actuator/` from nginx. Expose health without details; keep Prometheus on the internal network or a
   separate management port.
4. Add a one-line warning in the runbook: do not expose :8080 or :3000 without auth and TLS.

Regression test: a Compose config assertion that no service publishes on `0.0.0.0`; a preflight from
`https://evil.example` is rejected; `/actuator/prometheus` on :3000 returns 404.

### F2. A failed startup ingest is swallowed (High)

Evidence: `StartupIngestRunner.java:24` to `:30` catches `RuntimeException`, logs it and returns. The API then starts
normally. The container health check only asks `/actuator/health` for `UP` (`docker-compose.yml:62` to `:67`). The
smoke test later asserts 10 documents (`scripts/smoke-test.sh:18` to `:19`), but the health check does not.

Impact: a missing or unreadable corpus, or an embedding outage during startup, produces a green stack with zero
documents. A reviewer sees "API online" and an empty answer, which looks like a product failure rather than a
configuration error. It also makes the first-run experience non-deterministic.

Owner: Engineer.

Fix: if `INGEST_ON_STARTUP=true`, a failed ingest must fail startup or flip a readiness indicator. Add a readiness
group that includes `documentCount > 0` and the last ingest result. Keep liveness separate.

Regression test: start with `CORPUS_DIR` pointing at an empty directory and `INGEST_ON_STARTUP=true`; assert the
container is not reported ready and the reason is visible.

### F3. The data path has no integration tests and no CI (High)

Evidence:

- The six test classes are pure unit tests: `TextTest`, `HashEmbeddingClientTest`, `CitationVerifierTest`,
  `ExtractiveAnswererTest`, `ChunkerTest`, `HybridRankerTest`. None starts a Spring context, a database or an HTTP
  server.
- `reports/backend-tests.log` lists only those six classes and 24 tests.
- `frontend/package.json:6` to `:10` has `dev`, `build` and `preview`, no test script.
- Acceptance is a manual script that requires a running stack (`scripts/smoke-test.sh:1` to `:4`).
- There is no CI workflow in the tracked tree.

Impact: the parts most likely to break are untested: Flyway placeholder substitution, the pgvector cast and HNSW
query, `tsvector` generation, JSONB round trips, controller validation and error mapping, CORS, and the nginx proxy.
The suite can be green while the product is broken. That contradicts the product definition in the charter.

Owner: Engineer, with QA owning the plan.

Fix:

1. Testcontainers with `pgvector/pgvector:pg16`: run Flyway, ingest the seed corpus, assert 10 documents and 24 chunks,
   run both retrieval modes, assert tenant-free ranking and citation ids.
2. `@SpringBootTest` plus MockMvc: every endpoint, happy path and error path, including invalid UUID, empty question,
   `topK` bounds and a missing run.
3. One Playwright or equivalent browser smoke: load the dashboard, ask the demo question, see a citation, run the
   gold set, download the report.
4. A CI workflow that runs backend tests, frontend build and the browser smoke on every push.

Regression test: the CI check is required on the branch. A deliberately broken migration must fail the pipeline.

### F4. Spring Boot 3.4.5 is out of open-source support (High)

Evidence: `backend/pom.xml:10` pins `3.4.5`. Spring Boot 3.4 reached end of OSS support on 2025-12-31; 3.5 ended in
June 2026 (endoflife.date/spring-boot, retrieved 2026-12-05). The current supported line at this date is 4.x.

Impact: no further OSS security patches on the framework. For a product that will be public or maintained, this is a
release blocker. It also blocks a clean dependency-scanning story.

Owner: Engineer.

Fix: upgrade to a supported 4.x line, run the full suite, update the README stack line, and add a dependency lifecycle
check to CI. If the upgrade is deferred, record commercial support or an explicit, dated risk acceptance from the
human. "It works today" is not a support plan.

Regression test: a CI job fails when the framework line is past its published OSS support date.

### F5. Eval `topK` can disagree with the run (Medium)

Evidence: `EvalService.java:51` takes `requestedTopK` with no bounds. `EvalService.java:66` passes it to `aggregate`,
which stores it in `EvalMetrics` (`:117`). `RetrievalService.java:30` clamps the value it actually uses to 1 to 20.
`renderMarkdown` prints the stored value as "Retrieval top-k" (`EvalService.java:152`).

Impact: `POST /api/eval/run {"topK": 1000}` records a report labelled top-1000 while retrieval used 20. `topK: 0` or
a negative value records an impossible k. The metric is then not reproducible from its own label.

Owner: Engineer.

Fix: clamp and validate once at the controller or service entry; return the effective `topK` in both the JSON metrics
and the Markdown; add `@Min(1) @Max(20)` on the request record.

Regression test: requests with 0, 21 and 1000 return `metrics.topK` 1, 20 and 20 respectively, and the report label
matches.

### F6. Ingest does not know which embedding model produced the vectors (Medium)

Evidence: the skip decision compares only the file content hash (`IngestService.java:94` to `:101`). The model name
is used only for display (`:142`) and is not stored per document or chunk. The schema has no model or dimension
column (`V1__init.sql:3` to `:25`). The README tells the operator to recreate the volume only when the dimension
changes (`README.md:209` to `:212`).

Impact: switching from one 384-dimensional model to another, for example from the hash embedder to a real 384-d
model, leaves every old vector in place. Ingest reports "10 skipped" because the text did not change. Retrieval then
mixes vectors from two spaces. The failure is silent and the evaluation may still look plausible, which is worse.

Owner: Engineer.

Fix: store `embedding_model`, `embedding_dim` and an ingest configuration hash with each document or in a
`corpus_meta` table. Include them in the skip condition. On a model change, re-embed all chunks in a transaction and
record the change. Refuse to start if the configured dimension differs from the database column.

Regression test: ingest with model A, change the model name, ingest again, assert every chunk was rewritten and all
vectors carry the new model id.

### F7. An LLM-mode eval can outlive the proxy (Medium)

Evidence: `EvalService.java:54` to `:64` asks all 20 questions sequentially inside the HTTP request. Each LLM call
has a 60 s timeout (`LlmAnswerer.java:65`; `application.yml:39` to `:43`). nginx reads for at most 120 s
(`nginx.conf:19`). The frontend `fetch` has no timeout or abort (`api.ts:12` to `:28`).

Impact: a slow provider or a few retries can exceed 120 s. The browser sees a 504 while the server continues, and the
user cannot tell whether a run was stored. Twenty calls at the timeout would take 1200 s.

Owner: Engineer.

Fix: make eval a job: `202 Accepted` with a run id, a status field, and a poll endpoint; or impose a total budget
(for example 90 s) and fail the run cleanly with a stored partial status. Add an abort signal in the client.

Regression test: a stub provider that delays 10 s per call; the endpoint returns a job id within 1 s and the status
transitions to `running` then `complete` or `failed`, never a bare 504.

### F8. Question text in logs, and no retention (Medium)

Evidence: `AnswerService.java:71` to `:73` logs the question, truncated to 120 characters, at INFO. The logback
encoder writes JSON to stdout (`logback-spring.xml:3` to `:11`). Docker keeps those logs by default with no rotation
cap in `docker-compose.yml`. Eval reports are written to a bind mount and rows are inserted with no expiry
(`EvalService.java:139` to `:145`; `EvalRunRepository.java:24` to `:27`).

Impact: questions can contain personal or client data. Writing them at INFO puts that data in container logs, which
are often shipped or retained without the database's controls. Reports accumulate indefinitely. This conflicts with
the agency memory and privacy rule.

Owner: Engineer, with PM for retention policy.

Fix: log a hash or length at INFO, and the text only under an explicit debug flag. Add Docker log rotation
(`max-size`, `max-file`). Document a retention window and provide a delete command for runs and reports. State the
LLM egress path in the UI when LLM mode is on.

Regression test: capture logs at INFO for a known question and assert the text is absent; run the retention command
and assert old runs and files are gone.

### F9. Accessibility gaps (Medium)

Evidence:

- `--faint: #5d7085` (`styles.css:11`) is used for 10.5 to 11.5 px text: citation score (`:466` to `:470`), chunk id
  (`:480` to `:485`), stat hint (`:518`), document meta (`:581`), footnote (`:588`), footer (`:764`).
- Measured contrast of `#5d7085` on `#0a0e13` is 3.80:1, and on the card panel `#101722` it is 3.53:1. WCAG 2.2 AA
  requires 4.5:1 for normal text.
- Card entry animation (`:177` to `:189`) and spinners (`:277` to `:296`) have no `prefers-reduced-motion` guard.
- The theme is dark only (`:1` to `:19`). That is allowed, but it is not stated as a decision.

The good part: focus-visible rings exist (`:335` to `:342`), labels are associated, the answer region is a live
region, and tables are real tables.

Impact: low-contrast metadata is hard to read for low-vision users and on projectors. Motion-sensitive users cannot
turn off the rise and spin. A product that claims accessibility cannot ship this unchanged.

Owner: Designer for the token decision, Engineer for the CSS.

Fix: raise `--faint` to at least 4.5:1 on the panel, or reserve it for non-text decoration. Add a reduced-motion media
query that disables the rise, spin and smooth scroll. Record the single-theme decision in `design/spec.md`. Run axe
and a manual keyboard pass.

Regression test: an axe check in CI with zero serious violations; a contrast assertion for the token pairs; a
reduced-motion screenshot or computed-style check.

### F10. The design gate never happened (Medium)

Evidence: commit `9471816` has no `design/` directory. A concurrent Designer pass has started `design/research/` and
`design/mockups/`, but there is still no `design/README.md`, no spec and no recorded direction pick. Styling is one
845-line CSS file with tokens at `styles.css:1` to `:19`, a radial glow background at `:32` to `:35`, and gradient
cards at `:174`. There is no record of three directions, no component spec and no accessibility target written before
the UI.

Impact: the dashboard reads as a default AI developer tool: near-black slate, cyan accent, glow, gradient card. It is
tidy, but it is not a chosen identity. The user's complaint that the design is "the same AI class design" is
accurate. The deeper problem is governance: UI was implemented without a Designer, so there is no reference to
design against and every future change is a taste argument.

Owner: Designer. The System Designer owns the gate, not the visual direction.

Fix: run the D3 discovery path: references, three directions of the same content, a human pick, then tokens and a
component spec in `design/README.md` and `design/spec.md`. Keep the six existing primitives (`ui.tsx:3` to `:74`).
Do not start a redesign before the pick.

Regression test: the design gate checklist is required in the PR template for any UI change; CI or review rejects a
new screen without a `design/` reference.

### F11. Input and error hygiene (Medium)

Evidence: `AskRequest` has `@NotBlank` and nothing else (`ApiControllers.java:43`). `IllegalStateException` and
`IllegalArgumentException` are mapped to 400 with the raw message (`ApiExceptionHandler.java:30` to `:34`). The
ingest service puts absolute filesystem paths in those messages (`IngestService.java:66`, `:78`).

Impact: a multi-megabyte question reaches the embedding adapter and the logs. A configuration error tells an
unauthenticated caller the host's directory layout. Neither is catastrophic locally; both are wrong for a product.

Owner: Engineer.

Fix: add `@Size(max = 2000)` and trim; set a 64 KB request cap at nginx and the app; map missing corpus and
dependency failures to 503 with a safe message; log the detailed path server-side only.

Regression test: a 3000-character question returns 400; a missing corpus returns 503 with no path in the body.

### F12. Reproducibility and repository hygiene (Low)

Evidence: no `mvnw` in the tracked tree. Base images use floating tags: `maven:3.9-eclipse-temurin-21`
(`backend/Dockerfile:2`), `eclipse-temurin:21-jre` (`:10`), `node:22-alpine` (`frontend/Dockerfile:1`),
`nginx:1.27-alpine` (`:8`), `python:3.12-slim` (`embedding-service/Dockerfile:1`). A compiled
`embedding-service/__pycache__/embedding_service.cpython-312.pyc` is tracked, and `.gitignore:1` to `:7` does not
ignore it.

Impact: a rebuild months later can resolve different base layers. A committed `.pyc` is build output in source
control and can confuse a reader about what runs.

Owner: Engineer.

Fix: add the Maven wrapper, pin image tags to a minor or a digest, add `__pycache__/` and `*.pyc` to `.gitignore`,
remove the tracked file from the index, and add a reproducibility note to the runbook.

Regression test: a clean checkout builds twice with the same image digests; `git ls-files` contains no build output.

### F13. Local database credentials and role (Low)

Evidence: `POSTGRES_PASSWORD: groundtruth` and the same value in `application.yml:9` to `:11`. The app connects as
`POSTGRES_USER`, which is the database owner and, in the official image, a superuser.

Impact: acceptable for a loopback demo, not for a product. A SQL injection or a compromised API process would have
owner rights. The credentials are public in the repository.

Owner: Engineer.

Fix: keep defaults only for local; load shared deployments from a secret. Create an application role with DML on the
four tables and no DDL; run Flyway as a separate migration role.

Regression test: the app role cannot `DROP TABLE`; a migration run uses a different role.

### F14. Security headers (Low)

Evidence: nginx adds only `X-Content-Type-Options` and `Referrer-Policy` (`nginx.conf:11` to `:12`).

Impact: no clickjacking defence, no content security policy, no permissions policy. React escapes by default and the
frontend has no `dangerouslySetInnerHTML` or `innerHTML` (verified by search), so the immediate XSS risk is low. A
product should still send a baseline.

Owner: Engineer.

Fix: add `Content-Security-Policy` with `default-src 'self'`, `frame-ancestors 'none'`, `object-src 'none'`, and
`Permissions-Policy` with unused features disabled. Add HSTS only when TLS exists.

Regression test: a header assertion in the smoke test.

### F15. Report write and database row can diverge (Low)

Evidence: `EvalService.java:72` to `:78` inserts the row, then writes the files. If the write fails, the client gets a
500 but the row exists with no status. `eval_runs` has no status or error column (`V1__init.sql:38` to `:44`).

Impact: a run can appear in history while its report file is missing or the run is incomplete. Rare locally, but a
product needs a run state.

Owner: Engineer.

Fix: add `status` (`running`, `complete`, `failed`) and `error`; write files before marking complete, or derive files
from the database on demand.

Regression test: force a read-only reports directory; the run is stored as `failed` and the API returns a clear
error.

### F16. Dead code and unbounded output (Low)

Evidence: `ChunkRepository.findByIds` (`:108` to `:123`) has no caller. The reports directory grows without a cap
(`EvalService.java:139` to `:145`).

Impact: small dead surface today; a disk issue later.

Owner: Engineer.

Fix: remove the unused method or use it in the citation path; add retention (see F8).

## 5. What must change before Phase 1 can be called done

| Gate | Condition | Why it blocks |
|---|---|---|
| G1 | Close C1 (boundary) | The current "local only" claim is false |
| G2 | Close C2 (readiness) | Green health can mean an empty product |
| G3 | Close C3 (integration, contract, browser, CI) | The core data path is untested |
| G4 | Close C4 (supported framework, least-privilege DB) | No security patch path |
| G5 | Close C6 (validation and effective topK) | A metric can lie about its own k |
| G6 | Close C5 (embedding versioning) | A model change silently corrupts retrieval |
| G7 | Close C8 and C9 (accessibility and design gate) | UI is a product surface, not a demo ornament |
| G8 | Close or accept C7, C10, C11 in writing | Privacy, reproducibility and timeout risk need an owner and date |

QA must produce a testability sign-off, not just a test plan. PM must turn C1 to C11 into work packages with owners
and dates. RM must admit the fix work as T2, not as a T1 clean-up: C3 and C4 are multi-file and one is a framework
upgrade.

## 6. What I did not verify

- I did not run the stack. All runtime claims come from the captured `reports/` artifacts, which are E3 for that one
  run.
- I did not measure p95, concurrency, cold ingest, LLM latency, failure injection or backup and restore.
- I did not run an accessibility tool or a screen reader. The contrast findings are computed from the CSS tokens;
  interaction findings are static.
- I did not review the corpus content for prompt injection. The Phase 1 corpus is trusted and CC0.
- I did not verify the LLM provider path against a live endpoint or a key.
- I did not test the UI at 360 px in a browser. The CSS has breakpoints; the visual result is unverified.
- I did not audit dependencies beyond the framework lifecycle question.

These are QA and Inspector work, listed in `pm/testability-note-001.md`.
