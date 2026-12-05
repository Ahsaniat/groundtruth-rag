# Release 002: GroundTruth local release candidate

| Field | Value |
|---|---|
| ID | GT-P1-002 |
| Date | 2026-12-05 |
| Owner | Project Manager |
| Verdict | **GO for the reviewed local release candidate** |
| QA | GO, 0 open S1, 0 open S2, 6 accepted S3/S4 |
| Code build | local `main` at `08edd40` |
| Commit range | `9471816..08edd40`, 23 commits, plus the two prior local docs commits |
| Remote | `origin/main` at `08e3115`; 25 local commits ahead; nothing pushed |
| Product status | Reviewed local release candidate, not "Phase 1 done" |
| Approver | Human, through Artemis |

## 1. What was delivered

- **Field Notes (direction B)** in the production React frontend: Ask, Corpus and Evaluation from live API data, with the chosen sand, ink, persimmon system, Bricolage and Geist type, sentence-level receipts and the twenty-question report.
- **F1 boundary:** all four Compose ports bind `127.0.0.1`; CORS is an explicit allowlist; nginx serves `/api/` only and returns 404 for `/actuator`; health details are hidden.
- **F2 readiness:** a failed startup ingest stops the process; readiness is DOWN with zero documents or a failed last ingest; liveness is separate.
- **F3 tests:** 24 unit tests, 26 contract tests, 6 Testcontainers integration tests on `pgvector/pgvector:pg16`, one Playwright smoke at 360, 768 and 1440, and a CI workflow with backend, frontend and e2e jobs.
- **F4 framework and role:** Spring Boot 4.2.0, supported to 2027-12-31; runtime connects as `groundtruth_app`, which is not the database owner and cannot create tables.
- **Evidence:** nine screenshots, clean-volume rebuild, smoke suite, boundary and readiness probes, copy and accessibility checks.

## 2. Evidence

| Evidence | Path |
|---|---|
| QA report and verdict | `reports/qa-report-002.md` |
| QA raw evidence | `reports/qa-002/` |
| Backend suite, 56 tests | `reports/qa-002/backend-verify.log`, `reports/wp1b-full-verify.log` |
| Browser suite, 4 passed 2 skipped | `reports/qa-002/e2e.log` |
| Clean-volume rebuild and smoke | `reports/qa-002/clean-up.log`, `reports/qa-002/clean-smoke.log` |
| Boundary and readiness | `reports/qa-002/final-boundary.txt`, `reports/qa-002/readiness-down.log` |
| Screenshots | `reports/shots/fieldnotes-{ask,corpus,eval}-{360,768,1440}.png` |

## 3. Dispositions for QA findings

No S1 or S2 finding is open. All six findings are accepted for this local candidate and scheduled.

| ID | Sev | Disposition | Owner | Date |
|---|---|---|---|---|
| F-QA-01 | S3 | Accept. `http://localhost:3000` is the canonical URL and is documented. Add `127.0.0.1` to the allowlist or a clear alias note in Phase 1.1 | Engineer | 2026-12-12 |
| F-QA-02 | S3 | Accept for a loopback-only candidate. Replace the raw corpus path in a 400 with a fixed message and correlation id (F11) | Engineer | 2026-12-12 |
| F-QA-03 | S3 | Accept. Persist the last ingest result, or derive readiness from `ingest_runs`, in Phase 1.1 | Engineer | 2026-12-12 |
| F-QA-04 | S3 | Accept. Add the missing-corpus startup test and the zero-document readiness test. C2 is closed on manual evidence for this candidate | Engineer | 2026-12-12 |
| F-QA-05 | S4 | Accept. Run axe at 360 as well as 1440 | Engineer and Designer | 2026-12-12 |
| F-QA-06 | S4 | Accept. Point e2e screenshots at an ignored output folder, or regenerate only on purpose, so a test run does not dirty the tree | Engineer | 2026-12-12 |

## 4. Conditions on the release

- **C3 closes only after the first push** produces a green CI run that includes the e2e job. Until then C3 is partially closed. Owner: Artemis or the human who pushes.
- **C5, C6 full, C7, C10 and C11** remain carried to Phase 1.1. They block "Phase 1 done", not this candidate.
- The app is local and unauthenticated. Do not expose :3000 or :8080 without auth and TLS.

## 5. Release checklist

| Item | Status |
|---|---|
| Build frozen at `08edd40` | Done |
| Rollback | Local only: revert the merge or check out the prior commit; no remote state changed |
| Monitoring | `/actuator/health`, readiness and liveness verified; the real UI links to neither |
| Documentation | README and `docs/BUILD-AND-OPS.md` updated for Boot 4.2, the boundary and the runbook |
| Support and comms | Local, single operator; no client message needed |
| Human sign-off | Pending Artemis review |
| Push | Not done, by instruction |
| Post-deploy smoke | Not applicable yet; the pre-push smoke PASSed on a clean volume |

## 6. Release decision

PM recommends **GO** for the local release candidate and a push by Artemis after review. The push is the human-side action; no bot in this delivery may perform it. Once the push is green in CI, C3 closes and the remaining open work is the six accepted findings and the carried Phase 1.1 conditions.
