# WP2b evidence: Field Notes smoke, screenshots, axe and CI

| Field | Value |
|---|---|
| Package | GT-P1-002-WP2b |
| Date | 2026-12-05 |
| Repo | `/home/ahsan/artemis/projects/groundtruth` |
| Result | PASS: two defects fixed, 3-viewport Playwright smoke, 9 screenshots, axe clean, copy clean, e2e CI job |
| Push | none: `origin/main` remains `08e3115` |

## 1. Defects fixed

### Duplicate footer

The global footer was removed. Each screen keeps its own colophon. The issue line now carries the stack:

```text
Local stack / Spring Boot 4.2 / Java 21 / extractive answers / CC0 corpus
```

The Playwright smoke asserts one `footer.colophon`, zero `.site-footer`, and the stack text in `.issue` at every viewport. At 360 the issue line stacks the date and the stack text instead of hiding the second part.

### Evaluation on first open

The Evaluation screen now calls `api.runs()`, takes the newest run, and loads `GET /api/eval/runs/{id}` through a new frontend `api.run(id)` helper. It renders the scoreline and report link from the stored metrics and parses the stored Markdown per-question table into 20 rows. The per-question term check is not stored in a saved run, so those cells show `n/a` and the side note says so. `Run the gold set` remains the refresh action. If no run exists, the current empty state remains.

The smoke test proves the remount path: it runs the gold set, leaves Evaluation, returns, then asserts the scoreline, 20 rows and report link without another click.

## 2. Commits

Before the evidence commit:

```text
f08b394 test(web): add Playwright smoke, axe checks and the e2e CI job
29a72d8 fix(web): remove the duplicate footer and load the latest evaluation
14a1f68 docs(evidence): record the live Field Notes browser check
91a75d7 docs(evidence): capture the Field Notes build and serve checks
799e53e feat(web): implement the Field Notes direction
99a20a8 docs(evidence): note the remaining F11 gap
5f66618 docs(evidence): summarize the WP1b test and clean-run results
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

`origin/main` is `08e3115e26ad6cc5b75ce0d3e39bfff892b920de`. `HEAD` before this evidence commit was `f08b394`. This file and the screenshots are added in the next commit.

## 3. Playwright

Command:

```bash
cd frontend
npm run test:e2e
```

Result: 4 passed, 2 skipped, 0 failed. The two skips are the axe test on the mobile and tablet projects; axe runs only at 1440 by design. The smoke runs once per project.

```text
[mobile-360]  Field Notes live data on all three screens  passed
[tablet-768]  Field Notes live data on all three screens  passed
[desktop-1440] Field Notes live data on all three screens  passed
[desktop-1440] axe critical and serious checks at 1440     passed
```

Browser console errors: none on all three projects. Uncaught page errors: none on all three projects. Raw log: `reports/wp2b-e2e.log`.

The smoke checks:

- Ask the prefilled question, wait for the answer and verdict, assert at least one citation and 6 trace rows;
- Corpus has 10 documents, 24 chunks and 10 register rows;
- Evaluation runs the gold set, shows the scoreline, 20 question rows and a report link matching `/api/eval/runs/.../report`;
- leaving and returning to Evaluation loads the stored run without another click;
- one per-screen colophon, no global footer, stack text in the issue line.

## 4. Screenshots

All nine are full-page Chromium captures after the content settled.

| File | Pixels |
|---|---|
| `reports/shots/fieldnotes-ask-360.png` | 360 x 2156 |
| `reports/shots/fieldnotes-ask-768.png` | 768 x 1805 |
| `reports/shots/fieldnotes-ask-1440.png` | 1440 x 1723 |
| `reports/shots/fieldnotes-corpus-360.png` | 360 x 1947 |
| `reports/shots/fieldnotes-corpus-768.png` | 768 x 1199 |
| `reports/shots/fieldnotes-corpus-1440.png` | 1440 x 1145 |
| `reports/shots/fieldnotes-eval-360.png` | 360 x 2715 |
| `reports/shots/fieldnotes-eval-768.png` | 768 x 1937 |
| `reports/shots/fieldnotes-eval-1440.png` | 1440 x 1504 |

## 5. Overflow numbers

Recorded from the running page with `document.documentElement.scrollWidth` and `window.innerWidth`:

```text
360 ask    scrollWidth=360  innerWidth=360
360 corpus scrollWidth=360  innerWidth=360
360 eval   scrollWidth=360  innerWidth=360
768 ask    scrollWidth=768  innerWidth=768
768 corpus scrollWidth=768  innerWidth=768
768 eval   scrollWidth=768  innerWidth=768
1440 ask   scrollWidth=1440 innerWidth=1440
1440 corpus scrollWidth=1440 innerWidth=1440
1440 eval  scrollWidth=1440 innerWidth=1440
```

At 360 the assertion is `scrollWidth <= innerWidth + 1` on all three screens and it passed. Raw numbers: `reports/wp2b-overflow.txt`.

## 6. Accessibility

`@axe-core/playwright` installed cleanly. The audit ran on Ask with an answer, Corpus, and Evaluation at 1440 with the WCAG 2 A, AA, 2.1 AA and 2.2 AA tags.

Result: zero violations in all three screens, including zero critical and zero serious.

```json
{
  "ask": [],
  "corpus": [],
  "eval": []
}
```

Raw log: `reports/wp2b-a11y.log`. The smoke also verified focusable controls, one footer, skip link target, table headers, and 44 px mobile nav targets through the CSS and browser run.

## 7. Copy audit

Source, index and public assets have no banned marketing word and no U+2014. The built bundle has one `seamless` hit: it is React DOM's `seamless` HTML attribute name, not copy. Full commands and the exception: `reports/wp2b-copy-audit.md`.

The changed copy is listed there: the issue line, the stored-run loading line, the saved-run term note, and the stored-run miss wording.

## 8. CI

`.github/workflows/ci.yml` now has an `e2e` job:

- Node 22, npm cache, `npm ci`;
- `npx playwright install --with-deps chromium`;
- `docker compose -p groundtruth up -d --build`;
- a bounded readiness loop on `http://127.0.0.1:8080/actuator/health/readiness`;
- `npm run test:e2e` with `E2E_BASE_URL=http://localhost:3000`;
- upload `reports/shots`, `reports/playwright-report` and `reports/wp2b-a11y.log` with `if: always()`;
- `timeout-minutes: 30`.

The workflow YAML parses with three jobs: `backend`, `frontend`, `e2e`.

## 9. Build and serve

Build: `reports/wp2b-build.log` (npm ci plus npm run build, exit 0, 20.10 kB CSS and 249.97 kB JS).

Serve: `reports/wp2b-serve.log`. The rebuilt web image serves `GroundTruth: Field Notes`, `/api/meta` returns 200, `/actuator/prometheus` remains 404, and the web container is healthy.

## 10. What remains unverified

- The e2e job has not run on GitHub. Its commands ran locally against the Compose stack.
- The 127.0.0.1 alias still returns 403 for POST because the backend CORS allowlist is localhost only. This is the documented WP2a limitation; CORS was not widened, and Playwright uses `http://localhost:3000`.
- Axe ran at 1440 only, as scoped. Mobile and tablet accessibility were exercised by the smoke and overflow checks, not by axe.
- The screenshots are headless Chromium captures. No human design sign-off is claimed.
- The stack is left running at `http://localhost:3000` for QA.
- No backend, API contract or test suite change was made.
