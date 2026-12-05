# GroundTruth: design directions

Status: **decided.** The human chose **B, Field Notes**, on 2026-12-05. Three directions were drawn; B is the production direction. None is implemented in production yet.

Date: 2026-12-05
Owner: Designer
Scope: ask with citations, corpus status, evaluation report
Stack on record: React, TypeScript, Vite, Spring Boot 3, PostgreSQL 16 with pgvector

## Why this gate exists

The dashboard was built without the design gate. It reads as a generic dark AI dashboard: navy field, cyan glow, gradient cards, pill badges, three equal stat cards. The verifier, which is the product's differentiator, is a small badge. The citation is a footnote. The retrieval trace is hidden.

This work reopens the gate. It does not change production UI. It gives the human three distinct directions of the same real content, with desktop and mobile mockups, and a recommendation.

## The pick

| | A: Ledger | B: Field Notes | C: Proof Room |
|---|---|---|---|
| Role | Restrained, recommended base | Editorial, taste risk | Experimental, build risk |
| Mode | Dashboard / cockpit | Editorial / product | Instrument / cockpit |
| Dials | variance 3, motion 2, density 6, creativity 4 | variance 7, motion 4, density 4, creativity 8 | variance 9, motion 6, density 8, creativity 9 |
| Layout | Fixed left rail, 12-col main, answer and evidence in parallel | Masthead, asymmetric 12-col, lead column plus margin notes | Top instrument bar, 12-col bento |
| Colour | Paper `#F4F3EE`, ink `#1B1C18`, verdigris `#2E5D4D` | Sand `#EFE7D7`, ink `#211D17`, persimmon `#B5431F` | Graphite `#171A18`, bone `#ECE9DF`, amber `#D8A24A` |
| Type | Geist + Geist Mono | Bricolage Grotesque + Geist + Geist Mono | Space Grotesk + IBM Plex Mono |
| Hero | Claim and receipt on one line | Question as headline, verifier in the margin | Verifier as an instrument |
| Signature | 1px receipt rule under each supported sentence | Answer sets sentence by sentence, margin follows | Amber beam marks sentence and evidence together |
| Build cost | ~2.5 days | ~4 days | ~6 days |
| Why it fits | Best for repeated audit work; proof is read, not hunted | Strongest voice; makes the argument visible on first load | Strongest demo; the proof path is the interface |

Full details, palettes with hex roles and build notes are on the boards:

- `design/board-a.png`
- `design/board-b.png`
- `design/board-c.png`

## Recommendation

**Pick A, Ledger, as the production base.** It is the best fit for the stated users: engineers who check retrieval quality, citation support and evaluation results repeatedly. It puts the sentence, the citation and the verifier score in one row, and it keeps the density an audit tool needs. It is also the lowest build cost and the least likely to break at 360.

If the goal is a public launch or a portfolio piece first, **B, Field Notes** is the stronger brand surface. It is the direction I would choose for the README hero, a launch page or a conference demo, not for the daily console.

**C, Proof Room** is the strongest demo and the riskiest build. It should only be picked if the team wants the verifier to be the visible product and can spend the extra days on the mobile matrix and trace.

A sensible hybrid: **A's structure with B's evidence numerals and C's support bar.** Do not combine all three palettes or all three type systems. One system, one accent.

## What was delivered

- `design/research.md`: 20 references, the audit, five structures, three anti-patterns, three moods, type and colour directions, three hero ideas, three signature moments, real content inventory.
- `design/mockups/a-ledger.html`: three screens, responsive, real data.
- `design/mockups/b-field-notes.html`: three screens, responsive, real data.
- `design/mockups/c-proof-room.html`: three screens, responsive, real data.
- `design/mockups/shots/`: 27 screenshots at 360, 768 and 1440 for all three screens in all three directions.
- `design/board-a.png`, `board-b.png`, `board-c.png`: review boards with the direction notes, desktop and mobile.
- `design/mockups/ask-data.json`: the live ask response used in the mockups.
- `design/CREDITS.md`: font licences and sources.

Open a mockup at a chosen screen:

```text
design/mockups/a-ledger.html?screen=ask
design/mockups/a-ledger.html?screen=ingest
design/mockups/a-ledger.html?screen=eval
```

The same query works for B and C.

## Design QA

Run on 2026-12-05 at 360, 768 and 1440 for ask, corpus and evaluation in all three directions.

- No horizontal page overflow at 360. The only sideways scroll is the retrieval table inside its own container; on A at 360 the lexical column is dropped so vector and rerank fit, and on C at 360 the vector, lexical and fused columns are dropped so document, rerank and use fit.
- Touch targets: primary buttons are 44 to 48px on mobile; navigation links are at least 44px tall in the mobile rows.
- Focus: all controls have a visible 2px focus ring in the direction's accent.
- Contrast: body and labels were checked against their backgrounds. A body 15.4:1, A muted 5.9:1, A faint 4.9:1; B body 13.6:1, B muted 5.9:1, B faint 4.7:1; C body 14.4:1, C muted 6.6:1, C faint 5.3:1. The B accent is 4.5:1, so it is used for numerals and short labels only.
- Reduced motion: each direction has a `prefers-reduced-motion` rule that removes the entrance and the draw animations.
- Banned patterns: no Inter, no serif in a dashboard, no pure black, no AI purple or lavender, no neon glow, no gradient text, no three equal cards, no card-inside-card, no emoji, no custom cursor, no carousel, no scroll-jacking. The display faces are Geist, Bricolage Grotesque and Space Grotesk; all are sans.
- The mockups use real content from the running stack. No invented reviews, customers, quotes or round numbers.

Known gap: the local extractive answerer cannot produce an unsupported sentence, so the "flagged" state is specified and styled but not shown live. The evaluation screen does show two real misses: question 11 missed its expected term, question 15 missed its citation and its term. The flag treatment is documented in the direction boards and in `research.md`.

## Process findings

The original workflow skipped two gates. This document reopens the design gate; the System Designer gate is still separate.

- **Designer gate:** not triggered before the dashboard was built. Now triggered, with three directions. Production UI is still untouched.
- **System Designer gate:** not triggered. There is no ADR on record for platform, breakpoints, NFRs, data/API or the design-system plan. The design directions can be picked in parallel, but production work should not start until the System Designer has signed an ADR. That is a separate request to the System Designer.
- **Em dash rule:** `README.md`, `docs/*.md` and `frontend/src/*` have zero em dashes as of 2026-12-05. `frontend/dist/index.html` still has one in its meta description because it is a stale build. The source is clean; the Engineer should rebuild the artifact. The Designer did not edit production or `dist`.
- **Backend note:** `/api/status` returned HTTP 500 during content collection. The mockups use the persisted database rows and the demo JSON. That is an operations bug for the Engineer, not a design issue.

## Not done, by design

- No production React, CSS or backend change.
- No token file or component spec until the human picks a direction. Tokens and spec come after the pick, not before.
- No motion execution. The mockups use safe CSS entrance and draw animations only; the Motion Designer owns the final composition and export.
- No deployment, release approval, pricing or client message.
- No claim that a direction is implemented. The screenshots are mockups, not the built app.

## Next step

The human picks A, B, C or a named hybrid. Then the Designer writes `design/tokens.json` and `design/spec.md` for the chosen direction, the System Designer signs the ADR, and the Engineer implements against the spec. Until then, the current dashboard stays as the before state.
