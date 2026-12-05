# Charter 002: GroundTruth Phase 1 release candidate

| Field | Value |
|---|---|
| ID | GT-P1-002 |
| Date | 2026-12-05 |
| Owner | Project Manager |
| Client | Software Farm (portfolio project, local) |
| Requested by | Artemis, on the human's behalf |
| Approver | Human, through Artemis |
| Status | Active: scoped, designed, admitted |
| Method | Kanban with a single writer and a fixed release gate (requirements are stable) |
| Budget class | T2 for WP1 (500k in / 50k out / 3 h) plus T1 for WP2 (200k in / 25k out / 1 h). Combined ceiling 700k in / 75k out / 4 h wall clock |
| Fixed constraint | Scope and quality. Date flexes before either |
| Deadline | Release candidate to QA 2026-12-05 13:00 +06 (range 11:00 to 15:00). QA verdict by 16:00. Release decision 17:00. Confidence: medium |

## 1. Objective

Close the Phase 1 release gate in two moves:

1. Put the human-chosen design direction, **B: Field Notes**, into the production React frontend with the existing API unchanged.
2. Close the four High release blockers from `pm/architecture-review-001.md` (F1 to F4): the unenforced local boundary, the swallowed startup ingest failure, the missing database, HTTP-contract, browser and CI tests, and the unsupported Spring Boot line.

Then hand the result to QA for an independent Go/No-Go. Nothing is pushed to GitHub; Artemis reviews and pushes after QA.

This charter covers a **release candidate for review**, not the ADR's full "Phase 1 done" claim. Conditions C5, C6, C7, C10 and C11 stay open and are carried explicitly, not silently dropped (see section 7).

## 2. Why now

The architecture review returned **Conditional NO-GO for "Phase 1 done", GO for continued local demo use**. The design gate has since produced three directions, and the human picked B. The System Designer and Designer gates now exist, so production work may start. The remaining gap is delivery: implement the pick, harden the boundary, add the missing test layers, and get an independent verdict.

## 3. Deliverables and work packages

### WP0: Charter and dispatch (PM, done)

This charter, `pm/raci-002.md`, `pm/risk-register-002.md`, `pm/change-log.md`.

### WP1: Release-blocker hardening (Engineer, T2)

| ID | Deliverable | Acceptance |
|---|---|---|
| D3 | Enforce the local boundary | Every published Compose port is bound to `127.0.0.1`; CORS is an explicit allowlist from config (`http://localhost:3000`, `http://localhost:5173` by default); `nginx` no longer proxies `/actuator/`; health exposes status without details; the runbook warns not to expose 8080 or 3000 |
| D4 | Make startup ingest failure loud | With `INGEST_ON_STARTUP=true`, a failed or empty ingest makes startup fail or readiness report DOWN with a visible reason; liveness stays separate; the Compose health check no longer passes on an empty corpus |
| D5 | Supported framework and least-privilege DB role | Spring Boot on the supported line (4.x per ADR C4); the app connects with a non-owner role; README stack line updated |
| D6 | Test layers and CI | Testcontainers `pgvector/pgvector:pg16` integration tests for ingest, retrieval, ask and eval; MockMvc contract tests for every endpoint including invalid UUID, empty question, `topK` bounds and CORS rejection; one Playwright browser smoke; a CI workflow that runs backend tests, frontend build and browser smoke; captured evidence |

### WP2: Field Notes in production (Engineer, T1)

| ID | Deliverable | Acceptance |
|---|---|---|
| D2 | Field Notes UI on the real API | Ask, Corpus and Evaluation screens rebuilt from `design/mockups/b-field-notes.html` in React/TypeScript with the existing API; no endpoint, request or response-shape change; desktop, tablet and phone layouts; contrast, reduced motion and keyboard behaviour at WCAG 2.2 AA on the changed surfaces |
| D7 | Screenshots | New production-build screenshots at 360, 768 and 1440 for all three screens, saved under `reports/shots/` or `design/` |
| D8 | Copy pass | All user-facing copy, README and docs pass `avoid-ai-writing`; zero em dashes (U+2014) in source, docs or built HTML; colon used instead |

### WP3: Independent verification (QA, T1)

| ID | Deliverable | Acceptance |
|---|---|---|
| D9 | QA report with Go/No-Go | Independent test plan and execution against the Engineer's build; every acceptance criterion below has a result and evidence; severity owned by QA; explicit Go, Conditional GO or No-Go |
| D10 | Release evidence pack (PM) | Charter, commit range, test and build logs, QA report, screenshots, confirmation that nothing was pushed |

## 4. Acceptance criteria

Each one is testable by someone other than the author.

- **AC1 Boundary:** `docker compose config` shows no host port bound to `0.0.0.0`; a preflight from `https://evil.example` is rejected; `GET /actuator/prometheus` on `:3000` returns 404.
- **AC2 Readiness:** starting with an empty corpus and `INGEST_ON_STARTUP=true` yields an unready or failed API with the reason visible; the stack does not report healthy with zero documents.
- **AC3 Database tests:** integration tests start a real Postgres with pgvector, run Flyway, ingest the seed corpus, and assert document and chunk counts, both retrieval modes and citation ids.
- **AC4 HTTP contract:** every endpoint has a happy path and an error path test, including invalid UUID, empty question, `topK` below 1 and above 20, and a missing eval run.
- **AC5 Browser:** one automated browser test loads the app, asks the demo question, sees a citation and runs the gold set.
- **AC6 CI:** a workflow file runs backend tests, frontend build and browser smoke, and is runnable locally with documented commands.
- **AC7 Framework:** `pom.xml` is on a supported Spring Boot line at 2026-12-05, and the app role is not the database owner.
- **AC8 Field Notes:** all three screens render from the production build against the live API, with no horizontal page overflow at 360 px and usable controls at 360, 768 and 1440.
- **AC9 Accessibility:** contrast at least 4.5:1 for body and labels, visible focus, reduced-motion rule, real table semantics, keyboard pass recorded.
- **AC10 Copy:** zero em dashes in source, docs and built HTML; copy reviewed against `avoid-ai-writing`.
- **AC11 Evidence:** `mvn test` (or the container equivalent), frontend build and browser test logs are captured with the commit SHAs; screenshots exist at all three widths.
- **AC12 No push:** `git status` and remote tracking show local commits only; no `git push`, no remote branch change, no deployment.

## 5. Out of scope

- Multi-tenant auth, tenant columns, document upload, PDF or OCR.
- LLM provider tuning, cost work, or enabling LLM mode by default.
- Any change to API request or response shapes.
- Phase 2 scope, deployment, public link, domain, TLS, monitoring stack.
- Pricing, client messaging, or the GitHub push (Artemis does that after QA).
- New design directions or a hybrid; B is fixed by the human.
- Conditions C5, C6, C7, C10 and C11 from the ADR (carried with owners below).
- Motion design and video.

## 6. Assumptions and constraints

- The repo at `/home/ahsan/artemis/projects/groundtruth` is the working tree. Design and `pm/` are untracked and must be committed as part of the evidence.
- One writer per repo: Engineer, then QA, never both.
- The host has 11 GB RAM and about 3 GB free. Integration and browser tests run sequentially, with the Compose stack stopped first.
- Docker 29.6 and Node 22 are available; Maven is not on the host, so the backend build uses the Maven wrapper or the container.
- The corpus directory holds 10 CC0 documents plus one index or readme entry. The expected chunk count is asserted from the actual first run, not assumed.
- No secrets, no external sends, no push.
- Resource constraint: at most two agent threads run at once, counting PM. Engineer and QA never run in parallel, and no extra threads are opened. This is CR-005.
- Web automation pacing: automated browser steps pause 2 to 5 seconds between actions. This is CR-006.

## 7. Carried conditions (open after this release)

| ID | Condition | Disposition | Owner | Date |
|---|---|---|---|---|
| C5 | Embedding model and dimension versioning | Phase 1.1, before any model change | Engineer | 2026-12-12 |
| C6 | `question` and `topK` validation plus effective topK echo | Partly covered by AC4 contract tests; full fix in Phase 1.1 | Engineer | 2026-12-12 |
| C7 | Stop logging question text; retention and deletion | Phase 1.1 | Engineer and PM | 2026-12-12 |
| C10 | Repository hygiene (tracked `.pyc`, Maven wrapper, pinned images, headers) | Phase 1.1; the Maven wrapper may be added early for CI | Engineer | 2026-12-12 |
| C11 | Bounded eval job or total time budget | Phase 1.1 | Engineer | 2026-12-12 |

Until these close, the product may be called a reviewed local release candidate, not "Phase 1 done".

## 8. Critical path

`WP1 hardening (2 to 3 h) -> WP2 Field Notes (1 to 2 h) -> QA (1 to 2 h) -> PM evidence pack (20 min)`.

WP2 cannot start until WP1 commits, because the Field Notes screens must be built and screenshotted against the hardened stack. QA cannot start until both commits exist. Any slip on WP1 moves the whole date.

## 9. Definition of done

- Charter, RACI, risk register and change log exist.
- WP1 and WP2 are committed atomically on local `main`, with no push.
- Every acceptance criterion above has evidence or a QA finding.
- QA report states Go, Conditional GO or No-Go, with severity for every gap.
- Screenshots at 360, 768 and 1440 exist for Ask, Corpus and Evaluation.
- Copy check is clean.
- PM evidence pack names the commit range and the files.

## 10. Risks

See `pm/risk-register-002.md`. The top three: the Spring Boot 4 upgrade breaking the app, test runtime on a 3 GB free host, and Field Notes scope growth in the CSS port.
