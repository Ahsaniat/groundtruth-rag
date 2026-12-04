#!/usr/bin/env bash
# End-to-end demo against a running stack (default http://localhost:8080).
set -euo pipefail
API="${API:-http://localhost:8080}"
OUT="${OUT:-reports}"
mkdir -p "$OUT"

echo "1/3 ingest"
curl -fsS -X POST "$API/api/ingest" | tee "$OUT/demo-ingest.json"
echo

echo "2/3 ask"
curl -fsS -X POST "$API/api/ask" -H 'Content-Type: application/json' \
  -d '{"question":"Which index does pgvector use for approximate nearest neighbour search?","topK":6}' \
  | tee "$OUT/demo-ask.json"
echo

echo "3/3 evaluation"
curl -fsS -X POST "$API/api/eval/run" -H 'Content-Type: application/json' \
  -d '{"topK":6}' > "$OUT/demo-eval.json"
python3 - "$OUT/demo-eval.json" <<'PY'
import json, sys
report = json.load(open(sys.argv[1]))
m = report["metrics"]
print(json.dumps(m, indent=2))
print("run:", report["runId"])
print("report written to: reports/eval-" + report["runId"] + ".md")
PY
