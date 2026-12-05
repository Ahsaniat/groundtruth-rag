# WP1b evidence: test layers, CI and clean-volume first run

| Field | Value |
|---|---|
| Package | GT-P1-002-WP1b |
| Date | 2026-12-05 |
| Repo | `/home/ahsan/artemis/projects/groundtruth` |
| Base commit | `9471816` |
| Result | PASS: 56 backend tests, frontend build, clean-volume Compose run, smoke suite |
| Push | none: `origin/main` remains `08e3115` |

## 1. Commits

`git log --oneline 9471816..HEAD` before the evidence commit:

```text
3d71382 test(ops): verify a clean compose first run on Boot 4
e2cc286 ci: run backend tests and the frontend build on every push
ee253f8 test(api): pin the HTTP contract and validation bounds
9764360 test(api): cover the data path against a real pgvector database
bd5ec6c chore(evidence): capture the boundary and no-push proof
8ffc72a fix(ops): return 404 for actuator paths on the web port
9c617d1 build: move to Spring Boot 4.2 and a least-privilege runtime role
9060dd8 fix(api): make ingest status safe before the first run
1279f41 fix(api): make startup ingest failure and empty corpus visible
da92e29 fix(ops): enforce the loopback boundary
13cb279 docs: record the design and architecture gates for phase 1
```

This evidence file is added in the commit after `3d71382`. `git status --short` was clean before it was written, apart from this file and the full-verify log.

No push:

```text
$ git remote -v
origin  https://github.com/Ahsaniat/groundtruth-rag.git (fetch)
origin  https://github.com/Ahsaniat/groundtruth-rag.git (push)
$ git rev-parse origin/main
08e3115e26ad6cc5b75ce0d3e39bfff892b920de
$ git rev-parse HEAD
3d7138211f601b27b7975f8f9f31bda66967b109
```

`origin/main` was already two commits behind local `main` before WP1a (`23b88cc`, `9471816`). WP1b did not change that.

## 2. Test layers

### L1 unit tests

The six original classes still pass: `TextTest`, `HashEmbeddingClientTest`, `CitationVerifierTest`, `ExtractiveAnswererTest`, `ChunkerTest`, `HybridRankerTest`. 24 tests.

### L2 integration tests

Command:

```bash
cd backend
./mvnw -B -ntp -Dtest=DataPathIntegrationTest test
```

Result: `Tests run: 6, Failures: 0, Errors: 0, Skipped: 0` in 36.97 s. Raw log: `reports/wp1b-integration.log`.

The test starts Testcontainers `pgvector/pgvector:pg16` (Testcontainers 2.0.5, managed by Spring Boot 4.2.0), runs Flyway V1 and V2, and asserts:

- a clean database has 0 documents and 0 chunks after Flyway;
- the seed ingest reads 10 documents, inserts 10 and writes 24 chunks;
- the second ingest reports 10 skipped and 0 chunks written, with counts unchanged;
- lexical `ts_rank_cd` retrieval and dense pgvector retrieval both return ranked chunks with non-increasing scores;
- hybrid retrieval with `topK=6` returns 6 chunks;
- ask returns an answer containing HNSW, at least one citation, all citations in the retrieved set, `allSupported=true`, and the same first citation id on a second ask;
- the eval run has 20 questions, effective `topK=6`, persists one run, and the stored Markdown says `Retrieval top-k: 6`.

Test profile: `backend/src/test/resources/application-test.yml`, hash embedding, `../corpus`, `target/test-reports`, no HTTP embedding service.

### L3 HTTP contract tests

Command:

```bash
cd backend
./mvnw -B -ntp -Dtest=ApiContractTest test
```

Result: `Tests run: 26, Failures: 0, Errors: 0, Skipped: 0` in 3.93 s. Raw log: `reports/wp1b-contract.log`.

Coverage:

- every endpoint has a happy path: `/api/meta`, `/api/ingest`, `/api/ingest/status`, `/api/ask`, `/api/eval/run`, `/api/eval/runs`, `/api/eval/runs/{id}`, `/api/eval/runs/{id}/report`;
- invalid UUID returns 400 with `invalid_request`;
- empty question returns 400;
- 3001-character question returns 400;
- exactly 3000 characters and `topK=20` are accepted;
- `topK` 0, 21 and 1000 return 400 for both ask and eval;
- malformed JSON returns 400;
- missing eval run and missing report return 404 with `not_found`;
- unknown path returns 404 and wrong method returns 405;
- eval response echoes `metrics.topK=6`; a request without a body uses the default;
- CORS from `https://evil.example` returns 403; `http://localhost:3000` returns 200 with `Access-Control-Allow-Origin`.

Validation added in the production code: `@NotBlank @Size(max=3000)` on `question`, `@Min(1) @Max(20)` on `topK` for ask and eval, `@Valid` on the eval body, and a defense-in-depth clamp in `EvalService.run`. `HttpMessageNotReadableException` and `MethodArgumentTypeMismatchException` now map to 400 instead of the catch-all 500.

Implementation note: Boot 4's `@WebMvcTest` slice imports security auto-configuration. The test scope therefore includes `spring-boot-security` and `spring-security-test`, and MockMvc runs with `addFilters=false`. Production dependencies and the runtime filter chain are unchanged.

### Full verify

Command:

```bash
cd backend
./mvnw -B -ntp verify
```

Result: `Tests run: 56, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Raw log: `reports/wp1b-full-verify.log`.

Counts: 24 unit plus 26 contract plus 6 integration.

## 3. Frontend build

Command:

```bash
cd frontend
npm ci
npm run build
```

Result: exit 0. `dist/assets/index-BqQWz_5O.js` 238.69 kB, CSS 10.41 kB. Raw log: `reports/wp1b-frontend-build.log`.

## 4. CI

Workflow: `.github/workflows/ci.yml`, on every push to `main` and every pull request.

- backend job: Ubuntu, Temurin JDK 21, Maven cache, `backend/./mvnw -B -ntp verify`;
- frontend job: Ubuntu, Node 22, npm cache keyed on `frontend/package-lock.json`, `npm ci`, `npm run build`;
- permissions: `contents: read`; no secret, no deploy, no push step.

The workflow file was parsed locally with PyYAML, and both local commands were run. The GitHub-hosted workflow itself was not executed.

## 5. Clean-volume first run

Commands:

```bash
docker compose -p groundtruth down -v
docker compose -p groundtruth up -d --build
bash scripts/smoke-test.sh
```

Result: PASS. Raw logs: `reports/wp1b-clean-start.log`, `reports/wp1b-clean-smoke.log`.

Readiness after the fresh start:

```text
{"components":{"corpus":{"details":{"documents":10},"status":"UP"},"readinessState":{"status":"UP"}},"status":"UP"}
HTTP 200
```

Smoke output:

```text
meta
  docs: 10 chunks: 24 embedding: local-hash-384
ingest is idempotent
  scanned: 10 skipped: 10 chunksWritten: 0
ask returns a cited, verified answer
  citations: 1 faithfulness: 1.0
evaluation produces a report
  questions: 20 recall: 1.0 citationRecall: 0.95 faithfulness: 1.0
  stored runs: 1
PASS
```

The API log on the fresh volume shows Boot 4.2.0 and both migrations:

```text
Starting GroundTruthApplication v0.1.0 using Java 21.0.13.1
Migrating schema "public" to version "1 - init"
Migrating schema "public" to version "2 - runtime role"
Successfully applied 2 migrations to schema "public", now at version v2
ingest finished scanned=10 inserted=10 updated=0 skipped=0 chunks=24
```

The fresh database owner is `groundtruth`; the runtime role is `groundtruth_app` with `rolsuper=f`, `rolcreatedb=f`, `rolcreaterole=f`.

Exact images used:

| Image tag | Image ID | Notes |
|---|---|---|
| `groundtruth-api:latest` | `sha256:cb3ca1151d99f8e7c924ccc83e7a7ab159d1f8fa10ed753bffc46790b28d0f14` | rebuilt for this run |
| `groundtruth-web:latest` | `sha256:faedeb9cb1e9ff6272b8f2537317b2ad2b1b11674266e6653edc4d952b4971fd` | reused build, same nginx config |
| `groundtruth-embedding:latest` | `sha256:d37d4b7320e79bcae908c916a32202f946f7a250bb8b8d898c895bacb145f1f4` | unchanged service |
| `pgvector/pgvector:pg16` | `sha256:b0108689bf51bd54d3129130967d4adf7ba58b395a9ff6653aa598b5fe7d7ba3` | digest `sha256:484e838076e04939d27d3e176e91c86eea96236126023be8d3059761122e579f` |

Rebuilt-stack boundary checks (`reports/wp1b-clean-boundary.log`):

```text
GET /actuator/prometheus on :3000      404
GET /api/meta on :3000                 200
preflight from https://evil.example    403
preflight from http://localhost:3000   200
```

After the run, `docker compose -p groundtruth down` stopped the containers and kept the fresh volume.

## 6. Residual gaps

- The GitHub Actions workflow was not executed on GitHub. Its commands were run locally on the same host.
- No Playwright browser test was added. That belongs to WP2, per the package scope.
- The clean-volume eval artifacts were moved to `/tmp/opencode/gt-clean-eval/`; the committed smoke log records the metrics.
- The images are tagged `latest` locally, not pinned by digest. `pgvector/pgvector:pg16` has a digest recorded above; the three application images are local build outputs.
- No push, remote write, deploy or publish was performed.
- The integration test runs as the container user, so it proves the schema and data path, not the non-owner grant path. The non-owner role was proven on the fresh Compose volume in section 5.
- The UI was not changed. `frontend` was only built.
- F11 (Medium) remains open: an ingest or corpus failure can still return a 400 whose message contains
  the absolute corpus path. Validation and malformed-body handling were added; path sanitizing was not
  in this package.
