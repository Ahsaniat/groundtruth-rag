# RACI 002: GroundTruth release candidate

| Activity | PM | Engineer | QA | System Designer | Designer | Human |
|---|---|---|---|---|---|---|
| Charter, scope, schedule | A | C | C | C | I | I |
| Boundary and readiness fixes | A | R | C | C | I | I |
| Framework upgrade and DB role | A | R | C | C | I | I |
| Integration, contract, browser tests and CI | A | R | C | I | I | I |
| Field Notes implementation | A | R | I | I | C | I |
| Accessibility on changed surfaces | A | R | C | I | C | I |
| Copy pass (avoid-ai-writing, colons) | A | R | C | I | I | I |
| Test execution and severity | I | C | A/R | I | I | I |
| Go/No-Go | C | I | A/R | I | I | I |
| Release decision | A | I | C | I | I | R |
| Push to GitHub | C | I | I | I | I | A/R |

R = does the work, A = accountable, C = consulted, I = informed. One accountable owner per row. QA owns severity and the Go/No-Go. PM owns priority and the release recommendation. Only the human can override a No-Go, in writing.
