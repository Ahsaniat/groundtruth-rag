# Risk register 002: GroundTruth release candidate

Scoring: likelihood x impact, 1 to 5 each. Score 15 or above needs an owner, mitigation, trigger and date.

| ID | Risk | L | I | Score | Owner | Mitigation | Trigger | Date |
|---|---|---|---|---|---|---|---|---|
| R1 | Spring Boot 4 upgrade breaks Flyway, pgvector mapping or actuator config | 3 | 5 | 15 | Engineer | Timebox 90 min; run full suite; if blocked, stop and report with the failing stack, do not thrash | Two failed build attempts | 2026-12-05 |
| R2 | Testcontainers plus Playwright exhaust RAM (3 GB free) | 4 | 4 | 16 | Engineer | Stop Compose first; run sequentially; one browser project at a time; reuse images | OOM kill or container exit 137 | 2026-12-05 |
| R3 | Field Notes CSS port grows past T1 and delays QA | 3 | 3 | 9 | PM | Freeze B; port the mockup's tokens and layout, do not redesign; stop at 80 percent budget | WP2 over 1 h or 160k input | 2026-12-05 |
| R4 | CORS allowlist or loopback change breaks the browser smoke | 2 | 4 | 8 | Engineer | Use the same origins in Compose, config and the Playwright base URL | Browser preflight failure | 2026-12-05 |
| R5 | Em dash or AI-voice regression in new copy | 3 | 2 | 6 | Engineer | Grep gate in CI and a manual read; colon replaces the dash | Any U+2014 in source or dist | 2026-12-05 |
| R6 | Accidental push to GitHub | 1 | 5 | 5 | Engineer | No remote commands; PM verifies `git log origin/main..main` and remote refs after the run | Any change to `origin/main` | 2026-12-05 |
| R7 | Corpus count assumed wrong (11 directory entries) | 3 | 2 | 6 | Engineer | Assert counts from a clean first run, not from the plan text | Test expectation mismatch | 2026-12-05 |
| R8 | Release candidate is mistaken for ADR-complete Phase 1 | 2 | 4 | 8 | PM | Charter and QA report state the carried conditions C5 to C11 | Any external "Phase 1 done" claim | 2026-12-05 |

No risk is accepted without a named owner. R1 and R2 need a same-day decision if they trigger.
