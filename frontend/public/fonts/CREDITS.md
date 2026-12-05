# Credits and licences

## Typefaces

All fonts are self-hosted as WOFF2, subset to Latin: `frontend/public/fonts/` serves the app and `design/mockups/fonts/` serves the mockups. No remote font request is made by either.

| Family | Weights | Licence | Source |
|---|---|---|---|
| Geist | 400, 500, 600 | SIL Open Font License 1.1 | Vercel, via Fontsource |
| Geist Mono | 400, 500 | SIL Open Font License 1.1 | Vercel, via Fontsource |
| Bricolage Grotesque | 500, 600, 700 | SIL Open Font License 1.1 | Mathieu Triay, via Fontsource |
| Space Grotesk | 400, 500, 600 | SIL Open Font License 1.1 | Florian Karsten, via Fontsource |
| IBM Plex Mono | 400, 500 | SIL Open Font License 1.1 | IBM, via Fontsource |

The OFL permits embedding and redistribution. The font names are not renamed.

## Icons and graphics

All icons are inline SVG drawn for these mockups (check, cross, arrow, refresh, download, play). No icon library, emoji or third-party illustration is used.

No photography or stock imagery is used. The product screens contain real text from the GroundTruth corpus, which is CC0-1.0.

## Reference screenshots

`design/research/refs/` contains viewport screenshots of public pages, captured for design research only. They are not redistributed as assets and are not used inside the mockups. Names and URLs are listed in `design/research.md`.

## Data

The mockups use output from the running GroundTruth stack: `reports/demo-ask.json`, `reports/demo-eval.json`, the persisted evaluation report and the `documents`, `chunks` and `ingest_runs` tables. No customer data, personal data or invented reviews are present.
