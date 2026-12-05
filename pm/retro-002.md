# Retro 002: GroundTruth release candidate

| Field | Value |
|---|---|
| Date | 2026-12-05 |
| Scope | GT-P1-002, Field Notes plus F1 to F4 |
| Verdict | QA GO, 0 S1/S2, 6 accepted S3/S4 |
| Estimate | T2 hardening plus T1 Field Notes |
| Actual | About T2 plus two T1s, with one T0 fix |

## Planned versus actual

| Item | Planned | Actual |
|---|---|---|
| Charter to QA verdict | 06:20 to 16:00, range 11:00 to 15:00 for the candidate | 06:20 to 09:48, well inside the range |
| Hardening | T2 | T2, split into two packages after two provider outages |
| Field Notes | T1 | T1 for the port, plus T1 for the browser and screenshot layer, plus a T0 table fix |
| QA | T1, one pass | T1, one pass, zero bounces |
| Scope changes | none expected | Browser layer moved from F3 to the UI package; mobile table fix added after PM review |

## What went well

- Committing the gate artifacts first, then one commit per task, preserved all work across two provider outages.
- Supplying the exact Spring Boot version and support date removed the research step that stalled the first turn.
- The Engineer's 100, 61, 73, 77 and 17 tool-call runs produced real evidence rather than claims.
- QA reproduced the boundary, readiness and role on a clean volume instead of trusting the build logs.
- The PM review of the nine captures caught three defects that the automated checks did not: a duplicated footer, an empty Evaluation on entry, and an unreadable mobile table.

## What did not

- The first estimate treated the browser layer as part of hardening. It belongs with the UI, because testing the old UI twice wastes a cycle.
- The first Field Notes pass compressed the Evaluation table at 360 and used pale hit marks. Axe and overflow checks passed; the screenshots showed the defect.
- The e2e suite writes into tracked screenshot paths, so a test run dirties the tree. QA restored the files; the fix is scheduled.
- Two provider outages cost about 45 minutes. Smaller packages contained the loss.

## Data

- QA bounces: 0.
- Reopen cycles: 1 (mobile Evaluation table).
- Defects found before QA: 3 (duplicate footer, empty Evaluation state, table legibility).
- Defects found by QA: 0 S1, 0 S2, 4 S3, 2 S4.
- Escaped to the candidate: 0 S1/S2.
- Blocker age: the longest was the Boot 4 research stall, about 45 minutes, resolved by supplying the facts.

## Lessons for the next phase

1. Put the browser and screenshot layer in the same package as the UI change.
2. Review the rendered screenshots by eye before declaring a UI package done.
3. Keep a pinned version and support date in the brief when the work depends on an external lifecycle.
4. Budget T2 plus two T1s for a UI port with a real browser matrix on this host, not T2 plus one T1.
5. Make test output land in an ignored folder so evidence generation never mixes with source control.

## Follow-ups

- 2026-12-12: close or re-scope F-QA-01 to F-QA-06.
- At first push: require a green CI run, including e2e, to close C3.
- Phase 1.1: C5, C6 full, C7, C10 and C11.
