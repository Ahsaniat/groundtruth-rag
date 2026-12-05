# GroundTruth: design research

Date: 2026-12-05
Designer: Designer, Software Farm Agency
Stage: design gate 1, three directions before production
Status: research complete, directions delivered, no human pick yet
Budget: D3 discovery. Research, references and three directions. No production UI changed.

## The one job

An engineer asks a question, gets a short answer, and can see, for every sentence, which retrieved chunk supports it and whether the verifier agrees. Then they check that the same evidence still passes on a fixed gold set. The interface is an evidence workbench, not a chat product.

The current dashboard does the opposite: the answer reads like a chat reply, the citation is a footnote below it, and the verifier is a pill in the corner. The strongest part of the product, the link between a claim and its evidence, is the smallest thing on the screen.

## Where the current UI loses the argument

Reviewed `docs/screenshots/01-dashboard.png` to `03-evaluation.png` and `frontend/src/styles.css`.

- Near-black navy `#0a0e13`, a cyan radial glow, cyan accent, gradient cards with 16px radius, pill badges, a green glow dot, and a "GT" gradient mark. This is the current default AI dashboard look, and it is the same look the user objected to.
- Three equal stat cards in "Ingestion status", five equal metric cards in "Evaluation", and a stack of rounded cards everywhere else. The card grid is doing the hierarchy work that the content should do.
- The verifier is a small pill: "all sentences supported" or "N flagged". The sentence-level support score is a second line in a note, not the spine of the answer.
- Each citation is a card below the answer. The retrieval trace is hidden inside a closed `details`. The user has to open two layers to see why a sentence is trustworthy.
- Type is the system stack at 15px. There is no token file, no spec, no state inventory and no responsive evidence beyond a single screenshot at 1440. That is a process gap as much as a visual one.
- Copy has no em dashes in `README.md`, `docs/*.md` or `frontend/src/*` (checked 2026-12-05). The built `frontend/dist/index.html` still has one in its meta description because it is a stale build. The source rule is met; the artifact needs a rebuild by the Engineer.

## Reference log

Twenty references. Twelve pages were captured to `design/research/refs/`; three of those are unusable (a Cloudflare interstitial, a 403 page and a blank client-rendered canvas), leaving nine usable captures. The rest are product docs or live pages read without a screenshot. No reference code, copy or images were copied.

| # | Reference | URL | Capture | Pattern to borrow |
|---:|---|---|---|---|
| 1 | Arize Phoenix | https://arize.com/docs/phoenix | blocked, Cloudflare | Trace tree and evaluation scores in one investigation view |
| 2 | TruLens | https://www.trulens.org/ | saved | "Vibes to metrics" framing; feedback functions named in the interface |
| 3 | LangSmith | https://www.langchain.com/langsmith | saved | Trace tree, dataset runs, per-example comparison |
| 4 | Braintrust | https://www.braintrust.dev/ | saved | Experiment comparison with one row per example |
| 5 | Ragas | https://docs.ragas.io/ | docs | Metric definitions kept next to the score they explain |
| 6 | Elicit | https://elicit.com/ | saved | Evidence table with sources as columns and aligned snippets |
| 7 | Consensus | https://consensus.app/ | saved | Claim plus supporting and contradicting papers |
| 8 | Scite | https://scite.ai/ | blocked, 403 | Citation statements classified by support, not just linked |
| 9 | Semantic Scholar | https://www.semanticscholar.org/ | live | Citation context shown beside the paper, not in a footnote |
| 10 | Stripe Press | https://stripe.press/ | saved | Editorial type, full-bleed field, tiny metadata |
| 11 | Are.na | https://www.are.na/ | saved | Left-aligned index, huge whitespace, no card chrome |
| 12 | Pentagram | https://www.pentagram.com/ | saved | Type-led work grid, edge-to-edge composition |
| 13 | Linear | https://linear.app/ | blank canvas | Dense rails, hairline dividers, small functional type |
| 14 | Honeycomb | https://www.honeycomb.io/ | saved | Anti-pattern: centered hero, blue gradient, generic CTA pair |
| 15 | Grafana | https://grafana.com/ | live | Anti-pattern: panel chrome and legends competing with the data |
| 16 | Observable | https://observablehq.com/ | live | Notebook cells; data and narrative in the same column |
| 17 | Distill | https://distill.pub/ | live | Margin notes and annotated figures as first-class reading |
| 18 | Reuters Graphics | https://www.reuters.com/graphics/ | live | Annotation-led charts; the takeaway is written on the chart |
| 19 | Josef Müller-Brockmann, *Grid Systems in Graphic Design* | book, 1981 | not software | Strict grid, asymmetry, type as structure |
| 20 | Accounting ledger and library card catalog | physical reference | not software | One record per row, metadata right-aligned, fixed columns |

Capture notes: `design/research/refs/01-arize-phoenix.jpg` is a Cloudflare interstitial, not the product. `07-scite.jpg` is a 403 page. `09-linear.jpg` is a blank canvas because the content is client-rendered. Those three should not be presented as visual evidence.

## What the references teach

### Five structures worth borrowing

1. **Evidence workbench.** Phoenix, LangSmith and Braintrust all keep the answer, the trace and the scores in one investigation view. The user should not navigate to a second page to check a citation.
2. **Experiment matrix.** Braintrust and the Ragas report use one row per example and one column per check. Twenty questions with four checks is a matrix, not twenty cards.
3. **Citation as a statement.** Scite and Semantic Scholar attach a stance or context to a citation. A citation is not a link; it is a claim about support.
4. **Evidence table.** Elicit aligns source snippets in columns so the reader can compare passages. The evidence panel should be read in parallel with the sentence, not below it.
5. **Editorial index.** Are.na, Stripe Press and Pentagram get hierarchy from type, rules and whitespace rather than rounded cards. A data product can borrow that discipline without becoming a magazine.

### Three anti-patterns

1. **The generic dark AI dashboard.** Navy or near-black background, cyan or violet glow, gradient cards, pill badges, equal stat cards, mono uppercase kickers. It makes every product look like the same model output and it flattens GroundTruth's differentiator.
2. **Centered prompt plus three equal cards.** Consensus and Honeycomb both spend the first screen on a centered question and a row of generic tiles. It hides the real surface (answer, citations, evaluation) below the fold and says nothing about the product.
3. **Panel chrome overload.** Grafana-style dashboards let borders, legends, grid lines and controls outnumber the data. If every number has the same visual weight, the user cannot tell which one matters.

### Three moods

- **Audit room, 9am.** Warm paper, hard rules, quiet. The mood of a lab notebook that has been used, not staged.
- **Field notebook.** Sand paper, a persimmon marker, annotated margins. The mood of a report someone wrote by hand and then printed properly.
- **Instrument room at night.** Graphite panels, bone type, one amber signal. The mood of a tool that is switched on and being read carefully.

### Type directions

- **Geist + Geist Mono.** Neutral engineering. One sans, one mono, hierarchy by weight and rule. Fits the restrained direction.
- **Bricolage Grotesque + Geist + Geist Mono.** Editorial contrast without a serif, so the dashboard rule still holds. The display face does the talking; the body stays quiet.
- **Space Grotesk + IBM Plex Mono.** A technical pairing with more character than a system stack. Fits the instrument direction.

All fonts are SIL Open Font License and are stored locally in `design/mockups/fonts/` so the mockups have no remote dependency. Credits are in `design/CREDITS.md`.

### Colour directions

- **Warm paper + verdigris.** Paper `#F4F3EE`, ink `#1B1C18`, accent `#2E5D4D`, flag `#A43B2C`. The accent is a dark green with 6.8:1 contrast on paper. Quiet, but not grey.
- **Sand + persimmon.** Field `#EFE7D7`, paper `#FAF5EA`, ink `#211D17`, accent `#B5431F`. The accent is 4.5:1 on the field, which is the floor for small text, so it is used for numerals and short labels, never long body copy.
- **Graphite + amber.** Ground `#171A18`, panel `#1F2320`, bone `#ECE9DF`, accent `#D8A24A`. The amber is 7.7:1 on the ground. This is the experimental extension, not a repeat of the current cyan-on-navy theme.

## Three hero ideas

1. **The claim and its receipt on one line.** A numbered sentence, a citation numeral, and a support score in the same row. The evidence sits in a parallel column, not below the answer.
2. **The question as a headline, the verifier as a margin note.** The query is the largest thing on the page; the support state and chunk ids live in the outer margin like annotations in a report.
3. **The verifier as an instrument.** A support bar, a faithfulness number, and a trace where the two cited chunks are visibly lit out of the six retrieved. The proof path becomes the hero.

## Three signature moment ideas

1. **Receipt rule.** A 1px rule draws under each verified sentence and stops at the evidence panel. It is a quiet confirmation, not a scroll effect. Reduced motion: the rule is simply present.
2. **The answer sets.** Sentences and their margin notes arrive in a 70ms stagger, like type being set. Reduced motion: everything appears at once.
3. **The amber beam.** The active sentence and its cited evidence share one amber edge. On hover or focus the beam moves to the other evidence item. Reduced motion: the active state is static, no sweep.

## Content inventory used in the mockups

All values are from the running stack or the persisted demo data. No invented reviews, customers, quotes or round numbers.

| Screen | Real content |
|---|---|
| Ask | Question "What does the citation verifier check in each sentence?"; 2 sentences; citations `250eef0d` and `2845b351`; scores 0.349 and 0.271; support 1.000; 34 ms; 24 candidates; 6 chunks |
| Ask, trace | 6 rows with real vector, lexical, fused and rerank scores from `design/mockups/ask-data.json` |
| Corpus | 10 documents, 24 chunks, 384 dimensions, `local-hash-384`; real chunk counts and content hashes; run 3 at 18:09:15 UTC, 15 ms, 10 skipped; first run 1,620 ms, 24 chunks |
| Evaluation | Run `01fe9756`, 2026-12-04 18:09 UTC; 100.0% retrieval recall, 95.0% citation recall, 100.0% faithfulness, 90.0% expected term, 28.6 ms mean latency; question 11 term miss, question 15 citation and term miss |
| System | 10 documents, 24 chunks, API online, extractive baseline, no LLM configured |

Data source: `reports/demo-ask.json`, `reports/demo-eval.json`, `reports/eval-01fe9756-f22d-42ce-a200-d20f516f0eaa.md`, the live `/api/meta` response and the `documents` / `chunks` / `ingest_runs` tables. The `/api/status` endpoint returned HTTP 500 during collection; the mockups use the persisted rows instead. That is an operations bug for the Engineer, not a design change.

## Constraints and assumptions

- Product context: React, TypeScript and Vite front end. The mockups are static HTML for review, not production code.
- No production UI was changed. No backend code, deployment, pricing or client message was touched.
- The local extractive answerer cannot produce an unsupported sentence, so the "flagged" state is specified in the design but not captured live. The mockups show the all-supported state and keep the flag treatment in the design system. The evaluation screen does show two real misses (term and citation), so the failure language is exercised somewhere real.
- Mobile checks were run at 360, 768 and 1440. No horizontal page overflow at 360. The only horizontal scroll is a wide data table inside its own container.
- One accent per direction. Status colours (pass, flag, warn) are semantic, not decorative. No pure black, no neon glow, no AI purple, no Inter, no serif in a dashboard, no three equal cards, no card-inside-card.
- The mockups use a left rail, a masthead and a top instrument bar as three different navigation structures, on purpose. They are not three skins of the same layout.

## Open questions for the human pick

1. Which direction should the production UI follow: A Ledger, B Field Notes, C Proof Room, or a named hybrid?
2. If A: should the evidence column stay parallel on desktop, or collapse under each sentence at all widths?
3. If B: is the large question acceptable for daily use, or should the headline shrink after the first ask?
4. If C: is the dark instrument appropriate for a tool that may sit on a second monitor all day, or should it get a light "day" variant?
5. Is the evaluation matrix the primary screen for the next milestone, or is Ask still the entry point?

## Evidence

- Mockups: `design/mockups/a-ledger.html`, `b-field-notes.html`, `c-proof-room.html`. Each accepts `?screen=ask`, `?screen=ingest` or `?screen=eval`.
- Screenshots: `design/mockups/shots/` at 360, 768 and 1440 for all nine screen variants.
- Review boards: `design/board-a.png`, `board-b.png`, `board-c.png`.
- References: `design/research/refs/`.
- Data: `design/mockups/ask-data.json` plus the report files above.
