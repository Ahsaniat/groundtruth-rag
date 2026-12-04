#!/usr/bin/env bash
# Acceptance checks for a running stack. Exits non-zero on the first failure.
set -euo pipefail
API="${API:-http://localhost:8080}"
TMP="$(mktemp -d)"

fail() { echo "FAIL: $*" >&2; exit 1; }

echo "health"
curl -fsS "$API/actuator/health" | grep -q '"status":"UP"' || fail "api health"
curl -fsS "$API/actuator/prometheus" | grep -q 'groundtruth_ask' || fail "prometheus metrics"

echo "meta"
curl -fsS "$API/api/meta" > "$TMP/meta.json"
python3 - "$TMP/meta.json" <<'PY'
import json, sys
m = json.load(open(sys.argv[1]))
assert m["documentCount"] >= 10, m
assert m["chunkCount"] >= 10, m
print("  docs:", m["documentCount"], "chunks:", m["chunkCount"], "embedding:", m["embeddingModel"])
PY

echo "ingest is idempotent"
curl -fsS -X POST "$API/api/ingest" > "$TMP/ingest.json"
python3 - "$TMP/ingest.json" <<'PY'
import json, sys
s = json.load(open(sys.argv[1]))
assert s["documentsScanned"] == 10, s
assert s["skipped"] == 10, s
assert s["chunksWritten"] == 0, s
print("  scanned:", s["documentsScanned"], "skipped:", s["skipped"], "chunksWritten:", s["chunksWritten"])
PY

echo "ask returns a cited, verified answer"
curl -fsS -X POST "$API/api/ask" -H 'Content-Type: application/json' \
  -d '{"question":"Which index does pgvector use for approximate nearest neighbour search?","topK":6}' \
  > "$TMP/ask.json"
python3 - "$TMP/ask.json" <<'PY'
import json, sys
a = json.load(open(sys.argv[1]))
assert a["citations"], a
assert a["verifier"]["allSupported"] is True, a["verifier"]
assert "HNSW" in a["answer"], a["answer"]
assert any(c["docSlug"] == "vector-databases-pgvector" for c in a["citations"]), a["citations"]
print("  answer:", a["answer"][:160])
print("  citations:", len(a["citations"]), "faithfulness:", a["verifier"]["faithfulness"])
PY

echo "evaluation produces a report"
curl -fsS -X POST "$API/api/eval/run" -H 'Content-Type: application/json' -d '{"topK":6}' > "$TMP/eval.json"
python3 - "$TMP/eval.json" <<'PY'
import json, sys
r = json.load(open(sys.argv[1]))
m = r["metrics"]
assert m["questions"] == 20, m
assert 0 <= m["retrievalRecall"] <= 1, m
assert 0 <= m["faithfulness"] <= 1, m
assert len(r["markdown"]) > 500, "report is too short"
print("  questions:", m["questions"], "recall:", m["retrievalRecall"],
      "citationRecall:", m["citationRecall"], "faithfulness:", m["faithfulness"])
PY
curl -fsS "$API/api/eval/runs" | python3 -c 'import json,sys; runs=json.load(sys.stdin); assert runs, "no runs"; print("  stored runs:", len(runs))'

echo "PASS"
