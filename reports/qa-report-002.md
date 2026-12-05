# QA report 002: GroundTruth release candidate

| Field | Value |
|---|---|
| Package | GT-P1-002-QA |
| Date | 2026-12-05 |
| Verdict | **GO for the reviewed local release candidate** |
| Scope | AC1 to AC12, ADR C1 to C4 and C8 to C9, known issues (a) to (g) |
| Build | local `main` at `08edd40`, clean tracked tree at test start, `origin/main` at `08e3115` |
| Product edits | none. No push, no deploy, no remote write |
| Evidence | `reports/qa-002/`, `reports/shots/` |

This is a GO for the candidate as scoped in `pm/charter-002.md`. It is **not** a certification that Phase 1 is done. C5, C6 (full fix), C7, C10 and C11 remain carried.

## 1. What I ran

| Area | Command or check | Result |
|---|---|---|
| Repo truth | `git rev-parse HEAD`, `git log --oneline 9471816..HEAD`, `git remote -v`, `git rev-parse origin/main` | `08edd40`, 23 commits, `origin/main` still `08e3115`, no remote change |
| Backend | `JAVA_HOME=/tmp/opencode/jdk21 ./mvnw -B -ntp verify` | 56 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS |
| Frontend | `npm ci`, `npm run build` | exit 0, title `GroundTruth: Field Notes`, JS 250.09 kB, CSS 20.22 kB |
| Browser suite | `npm run test:e2e` at 360, 768, 1440 | 4 passed, 2 skipped, 0 failed in 49.3 s; no console or page errors |
| Manual GUI | built-in browser at `http://localhost:3000` | Ask, Corpus, Evaluation clicked; console clean on localhost |
| Boundary | `docker compose config`, preflight and actuator probes | 4 ports on `127.0.0.1`; evil origin 403; localhost 3000; actuator on 3000 404; health status only |
| Readiness | jar with empty corpus, `INGEST_ON_STARTUP=true`; separate empty DB with `false` | startup exits 1 with the reason; readiness 503 DOWN with reason |
| Clean volume | `down -v`, `up -d --build`, readiness, `scripts/smoke-test.sh` | PASS, 10 docs, 24 chunks, stack left up |

Environment: JDK 21.0.13.1, Node 22.22.1, Docker 29.6.2, Compose 2.39.4, 11 GB RAM. Integration and browser runs were sequential. Browser steps were paced.

## 2. Acceptance criteria

| AC | Result | Evidence |
|---|---|---|
| AC1 Boundary | **Pass** | `qa-002/boundary-http.txt`, `qa-002/final-boundary.txt`: 4 loopback binds, `https://evil.example` 403, `http://localhost:3000` 200, `/actuator/prometheus` 404, health has no details |
| AC2 Readiness | **Pass** | `qa-002/readiness-empty-startup.log`: exit 1, `Corpus directory has no .md files`; `qa-002/readiness-down.log`: readiness 503 DOWN, `corpus has no documents`, health DOWN. Gap: no automated test pins this (F-QA-04) |
| AC3 Database tests | **Pass** | 6 `DataPathIntegrationTest` tests on `pgvector/pgvector:pg16`: 10 docs, 24 chunks, lexical and dense retrieval, citation ids, ask, eval |
| AC4 HTTP contract | **Pass** | 26 contract tests plus live probes: empty 400, 3001 chars 400, `topK` 0/21/1000 400, invalid UUID 400, missing run 404, unknown path 404, wrong method 405 |
| AC5 Browser | **Pass** | e2e asks the demo question, asserts a citation and 6 trace rows, runs the gold set, asserts 20 rows and the report link |
| AC6 CI | **Pass with caveat** | `.github/workflows/ci.yml` has backend, frontend and e2e jobs and is locally runnable. The e2e job has not run on GitHub (known issue d) |
| AC7 Framework and role | **Pass** | `pom.xml` parent 4.2.0; endoflife.date lists 4.2 EOL 2027-12-31; 10 runtime connections as `groundtruth_app`; `CREATE TABLE` denied |
| AC8 Field Notes | **Pass** | e2e at 3 widths, 9 screenshots audited: no page overflow, all three screens render live data |
| AC9 Accessibility | **Pass** | axe clean at 1440; keyboard order and 2 px focus outlines; skip link to `#main`; reduced-motion rule; table caption and 6 headers; marker contrast 6.02:1 pass, 6.05:1 fail with `hit`/`miss` text |
| AC10 Copy | **Pass** | zero U+2014 in tracked files, `frontend/src`, `frontend/dist`; no banned hype words |
| AC11 Evidence | **Pass** | logs above; 9 screenshots at 360/768/1440; commit SHAs recorded |
| AC12 No push | **Pass** | `HEAD 08edd40`, `origin/main 08e3115`; tracked tree clean apart from this report and `reports/qa-002/` |

Functional numbers on the fresh volume: second ingest `scanned=10 skipped=10 chunksWritten=0`; ask returns 2 sentences, 1 citation, `allSupported=true`, faithfulness 1.0; eval returns 20 questions, `topK=6`, recall 1.0, citation recall 0.95, faithfulness 1.0; Markdown report 200 with `text/markdown`.

Layout: page `scrollWidth` equals `innerWidth` at 360, 768 and 1440 on all three screens. The Evaluation table scrolls inside its own box (569 px table in a 328 px region) with a labelled, focusable wrapper. All nine screenshots were checked full frame: no clipping, collision or missing state.

## 3. Findings

| ID | Sev | Finding | Evidence | Owner | Disposition |
|---|---|---|---|---|---|
| F-QA-01 | S3 | The CORS allowlist omits `http://127.0.0.1:3000`, so Ask, re-index and eval fail from that origin with `Request failed (403)`. `localhost:3000` works. Reproduced (known issue a) | `qa-002/boundary-http.txt`, `qa-002/TC-011_cors-127-ask-403.png` | Engineer | Document localhost as canonical now; allow the loopback alias or add an explicit config note in Phase 1.1 |
| F-QA-02 | S3 | A failed ingest returns 400 with the absolute corpus path: `Corpus directory has no .md files: /tmp/opencode/empty-corpus` (F11). Startup log also shows it. Reproduced | `qa-002/readiness-down.log` | Engineer | Replace the raw path with a fixed message and a correlation id. Carried to Phase 1.1 |
| F-QA-03 | S3 | The last-ingest-failed flag is `volatile` in `IngestService` (line 46), not persisted. A restart clears it, so readiness can read UP after a failed ingest while older documents still exist | source inspection, `qa-002/readiness-down.log` | Engineer | Persist the last ingest result or derive it from `ingest_runs`; Phase 1.1 |
| F-QA-04 | S3 | No automated test covers AC2. The suite has no readiness, empty-corpus or startup-failure case; C2 is currently protected by manual QA only | `backend/src/test`, `qa-002/readiness-*.log` | Engineer | Add a missing-corpus startup test and a zero-document readiness test |
| F-QA-05 | S4 | axe runs at 1440 only; the mobile and tablet projects skip it by design. Manual checks at 360 found no issue | `qa-002/e2e.log`, `wp2b-a11y.log` | Engineer and Designer | Add axe to the 360 project or record a dated acceptance |
| F-QA-06 | S4 | `npm run test:e2e` writes into the tracked `reports/shots/` and `reports/wp2b-overflow.txt`, so any suite run leaves the tree dirty. QA restored them to HEAD | `git status` after the run | Engineer | Point screenshots at an ignored output folder, or regenerate them only intentionally |

No S1 or S2 defect was found.

## 4. Known issues, reproduced and rated

| Issue | Result | Severity |
|---|---|---|
| (a) 127.0.0.1 CORS POST 403 | Reproduced on the live stack | S3, F-QA-01 |
| (b) corpus path in a 400 body (F11) | Reproduced with an empty corpus | S3, F-QA-02 |
| (c) last-ingest flag in memory | Confirmed in code and by restart semantics | S3, F-QA-03 |
| (d) e2e CI job never ran on GitHub | Confirmed: no push, so no run possible | S3 process gap, AC6 caveat |
| (e) axe at 1440 only | Confirmed: 2 skips | S4, F-QA-05 |
| (f) application images are local `latest` | Confirmed by `docker images` | S4, carried with C10 |
| (g) LLM mode not exercised | Confirmed: `answerMode=extractive`, `llmConfigured=false` | S3 test gap, out of candidate scope |

## 5. ADR conditions

| Condition | Status |
|---|---|
| C1 boundary | **Closed**: loopback binds, allowlist, actuator off the web port |
| C2 readiness | **Closed on behaviour**: startup fails on empty corpus; zero documents reads DOWN. Regression test missing (F-QA-04) |
| C3 tests and CI | **Partially closed**: unit, integration, contract and browser layers exist and pass locally; the workflow is defined. The ADR evidence asks for a CI run on the commit, which cannot exist before the first push |
| C4 framework and role | **Closed**: Boot 4.2.0 supported to 2027-12-31; runtime role is not the owner |
| C8 accessibility | **Closed for changed surfaces**: axe, contrast, focus, keyboard, reduced motion, table semantics. Width coverage is 1440 for axe only |
| C9 design gate | **Closed**: `design/README.md`, three directions, tokens and component guidance exist |
| C5, C6 full, C7, C10, C11 | **Carried**, per charter section 7 |

## 6. Not tested, and why

- p95, load, concurrency, cold ingest timing and resource exhaustion: no capacity target in this candidate, single-user local scope.
- Backup and restore, and report retention: Phase 1.1, open C7.
- LLM provider behaviour and cost: no key, extractive mode is the release default.
- Multi-user, auth and tenant isolation: explicit Phase 2 non-goal.
- Screen-reader pass: axe plus keyboard only; no NVDA or VoiceOver on this host.
- GitHub-hosted CI execution: blocked by the no-push rule, not by a defect.
- Dependency scan and image digest pinning: carried with C10.

## 7. Residual risks

1. The 127.0.0.1 alias still breaks writes for anyone who ignores the documented localhost URL.
2. F11 leaks a local path in an error body; low impact on a loopback-only stack, still worth fixing.
3. A restart can hide a failed ingest because the flag is in memory.
4. AC2 and the empty-corpus path have no automated guard.
5. The CI e2e job is unproven on GitHub until the first push.
6. Images are local `latest` tags, so rebuilds are not bit-reproducible.

## 8. Verdict

**GO** for the reviewed local release candidate. All 12 acceptance criteria pass, 56 backend tests and the 3-viewport browser suite pass, the boundary and readiness behaviours are proven on the live stack, and no S1 or S2 defect is open.

Conditions for the record: PM dispositions the six S3/S4 findings above, and the first post-QA push must produce a green CI run, including the e2e job, to close C3's last piece. C5, C6 (full fix), C7, C10 and C11 stay carried, so the product remains a reviewed local release candidate, not "Phase 1 done".

No product code, tests, Dockerfiles or CI files were edited. Nothing was pushed.
