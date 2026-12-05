# Change log

Every scope, time or cost change gets options, a decision and a named decider.

| ID | Date | Request | Options | Decision | Decider | Effect |
|---|---|---|---|---|---|---|
| CR-001 | 2026-12-05 | Artemis brief says "upgrade Spring Boot to a supported 3.5.x" | (a) 3.5.x, (b) 4.x | (b) 4.x | PM, under ADR C4 | 3.5 reached end of OSS support on 2026-06-30 per `pm/architecture-review-001.md` F4, so "supported 3.5.x" does not exist at 2026-12-05. The ADR requires a supported line; QA verifies the actual version and its support date |
| CR-002 | 2026-12-05 | ADR C5, C6, C7, C10, C11 are Medium or Low and outside the four blockers | (a) fix all now, (b) carry with owners | (b) carry | PM | Phase 1 may not be called done until they close. This release is a reviewed candidate. C6 validation is partly exercised by contract tests |
| CR-003 | 2026-12-05 | Delivery must not push | (a) push after QA, (b) local only | (b) local only | PM | Artemis reviews and pushes. Engineer and QA may not run `git push` or change remote refs |
| CR-004 | 2026-12-05 | Design direction fixed at B | (a) B, (b) hybrid A+B | (a) B | Human, recorded in `design/README.md` | No new directions. The Designer's earlier A recommendation is superseded by the human pick |
| CR-005 | 2026-12-05 | Laptop is resource constrained; OMB crashed once | (a) parallel Engineer and QA, (b) one teammate at a time | (b) serial | Human, through Artemis | At most two agent threads run at once, counting PM. Engineer runs alone, reports, then QA runs alone. One Engineer thread is reused for all packages. No parallel QA prep, no extra threads |
| CR-006 | 2026-12-05 | Websites treat fast automation as suspicious | (a) fastest possible, (b) paced actions | (b) paced | Human, through Artemis | Automated browser steps pause 2 to 5 seconds between actions. The Playwright smoke and QA browser pass use explicit waits, not tight loops |
| CR-007 | 2026-12-05 | The browser layer sat in WP1, but testing the old UI would waste the work | (a) test the old UI, (b) move the browser layer into WP2 | (b) move | PM | WP2 split into the UI port, the browser and screenshot layer, and one mobile table fix. Estimate moves from T2 plus T1 to about T2 plus two T1s. The charter scope is unchanged |
| CR-008 | 2026-12-05 | QA returned GO with 0 S1/S2 and six S3/S4 findings | (a) fix all before release, (b) accept with owners and dates, (c) ignore | (b) accept | PM, human sign-off pending | The six findings are recorded in `pm/release-002.md` with owners and 2026-12-12 dates. The first push must produce a green CI run, including e2e, to close C3. C5, C6 full, C7, C10 and C11 stay carried |
