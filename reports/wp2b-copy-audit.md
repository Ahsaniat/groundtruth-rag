# WP2b copy audit

Date: 2026-12-05
Method: manual pass against `avoid-ai-writing`, plus source and built-output greps. No em dash is used in any changed copy.

## Strings changed

- Removed the duplicate global footer. The per-screen colophon is now the only footer. The issue line carries the stack:
  `Local stack / Spring Boot 4.2 / Java 21 / extractive answers / CC0 corpus`
- Evaluation loading: `Loading the latest stored run`.
- Stored-run note: `Loaded from the saved run. Per-question term checks are not stored, so those cells show n/a.`
- Stored-run misses: `No retrieval or citation misses` and `Term checks are not stored in the saved report; retrieval and citation checks have no misses.`

No hype adjectives or filler were introduced. The copy uses concrete verbs and short sentences.

## Greps

Source, index and public assets:

```text
$ grep -RniE '\b(seamless|robust|empower|unlock|revolutionary|cutting-edge|game-changing|effortless|elevate|leverage|world-class|best-in-class|unleash)\b' frontend/src frontend/index.html frontend/public
no matches
```

Built output:

```text
$ grep -RniEo '\b(seamless|robust|empower|unlock|revolutionary|cutting-edge|game-changing|effortless|elevate|leverage|world-class|best-in-class|unleash)\b' frontend/dist
frontend/dist/assets/index-C5YLLx2_.js:49:seamless
```

That one hit is not UI copy. It is React DOM's `seamless` HTML attribute name in the minified property list: `case"seamless":`. The source has no match. No other banned word appears in the built output.

Em dash:

```text
$ grep -RnP '\x{2014}' frontend/src frontend/index.html frontend/public frontend/dist
no matches
```

## Result

PASS for the copy rule: no em dash, no banned marketing word in authored copy, and no unfounded claim added. The only built-output match is a framework HTML attribute name.
