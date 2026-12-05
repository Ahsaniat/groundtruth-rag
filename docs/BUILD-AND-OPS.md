# GroundTruth: build and ops note (Phase 1)

## What runs

Every published port is bound to loopback. Docker rejects connections from other hosts even when the
host has a public interface.

| Service | Image | Host binding | Purpose |
|---|---|---|---|
| `db` | `pgvector/pgvector:pg16` | `127.0.0.1:5433` → 5432 | PostgreSQL 16 with pgvector |
| `embedding` | built from `embedding-service/` | `127.0.0.1:8090` → 8080 | OpenAI-compatible hashing embedder |
| `api` | built from `backend/Dockerfile` | `127.0.0.1:8080` → 8080 | Spring Boot 4.2 API on Java 21 |
| `web` | built from `frontend/Dockerfile` | `127.0.0.1:3000` → 80 | nginx + React build |

Named volume `groundtruth_pgdata` holds the database. `./reports` is bind-mounted into the API so
evaluation reports appear on the host. The API container runs as uid 1000; on Linux make sure
`reports/` is writable by that user (it is in this checkout).

## First run

```bash
docker compose up -d --build
docker compose ps
curl -s localhost:8080/actuator/health/readiness
```

The API waits for the database and embedding service health checks, runs Flyway, then ingests the
corpus. First startup takes roughly 30 to 60 seconds on a warm image cache. Open http://localhost:3000.

Readiness is not liveness. Liveness answers whether the process is running. Readiness is UP only
when the corpus has at least one document and the last completed ingest did not fail. The Compose
health check waits on readiness. With `INGEST_ON_STARTUP=true`, a missing corpus directory, an empty
corpus, or an embedding failure stops the API during startup: the container exits and the reason is
in `docker compose logs api`. It does not start green with zero documents.

## Verify

```bash
bash scripts/smoke-test.sh
bash scripts/demo.sh
```

The same checks run in CI (`.github/workflows/ci.yml`) on every push and pull request. Locally:

```bash
cd backend && ./mvnw -B -ntp verify     # unit, Testcontainers integration, MockMvc contract
cd frontend && npm ci && npm run build  # tsc --noEmit and the production bundle

# With the Compose stack running at localhost:3000:
cd frontend
npx playwright install chromium
npm run test:e2e                        # 360, 768 and 1440 smoke plus axe
```

The backend suite needs JDK 21 and Docker for the Testcontainers database. It uses no external
service and no secret. The wrapper downloads Maven 3.9.11; the CI job installs Temurin 21.

`smoke-test.sh` exits non-zero on the first failed assertion: health, metrics, 10 documents, 24
chunks, idempotent second ingest, a cited HNSW answer with faithfulness 1.0, and a 20-question report.

## Logs and metrics

```bash
docker compose logs -f api          # JSON logs (logstash encoder)
curl -s localhost:8080/actuator/prometheus | grep groundtruth_
```

Metrics: `groundtruth_ask_requests_total`, `groundtruth_ask_latency_seconds`,
`groundtruth_ingest_documents_total{result=...}`, `groundtruth_eval_runs_total`.

## Common operations

- **Re-ingest after editing the corpus:** `curl -X POST localhost:8080/api/ingest`. Unchanged files
  are skipped by content hash; changed ones replace their chunks.
- **Change the embedding model:** set `EMBEDDING_BASE_URL`, `EMBEDDING_MODEL` and `EMBEDDING_DIM`,
  then recreate the database volume (`docker compose down -v`) because the pgvector column
  dimension is fixed by the first migration.
- **Enable an LLM:** add `ANSWER_MODE=llm`, `LLM_BASE_URL`, `LLM_API_KEY`, `LLM_MODEL` to `.env`.
  Nothing is sent anywhere unless these are set.
- **Stop:** `docker compose down`. Data survives in the named volume.
- **Reset:** `docker compose down -v` removes the database volume; the next start re-ingests.

## Failure modes

| Symptom | Cause | Fix |
|---|---|---|
| API exits at startup, corpus error | `CORPUS_DIR` missing, empty, unreadable, or the embedder failed | read `docker compose logs api`; fix the path or the embedder |
| API is running but readiness is DOWN | the corpus has zero documents or the last ingest failed | check `curl -s localhost:8080/actuator/health/readiness` and the API log |
| API restarts, Flyway error | database not ready or wrong credentials | check `docker compose ps`, `docker compose logs db` |
| Report download 404 | run id belongs to another volume | re-run evaluation; reports are per database volume |
| `reports/` not writable | host uid differs from 1000 | adjust ownership or run the API as your uid |
| Port already in use | 3000/8080/5433/8090 occupied | change the host side of the port mapping |

## Security and cost

No paid service is required and no data leaves the stack by default. The database, embedding
service, API and web server are all published on `127.0.0.1` only. nginx proxies `/api/` and nothing
else: `/actuator/` on port 3000 returns 404, and Actuator health returns status without details.
Prometheus metrics stay on the API port on loopback. The readiness group shows a document count and a
fixed reason, never a filesystem path or a raw exception.

The API has no authentication in Phase 1. Do not change the bind address or expose port 8080 or
3000 beyond loopback without adding authentication and TLS first. CORS allows only the origins in
`CORS_ALLOWED_ORIGINS` (default `http://localhost:3000,http://localhost:5173`); it is not a
substitute for authentication.

The runtime connects as `groundtruth_app`, which has DML on the four application tables and the
ingest sequence only. Flyway connects as the database owner (`FLYWAY_USER`) for migrations and
extension creation. The runtime role cannot create, alter or drop a table.

If an LLM endpoint is configured, questions and retrieved chunks are sent to that provider.

## Measured results

- Backend: 24 unit tests, 0 failures (`reports/backend-tests.log`).
- Frontend: production build passes (`reports/frontend-build.log`).
- Acceptance: PASS (`reports/smoke-test.log`).
- Evaluation: 20 questions, retrieval recall 100%, citation recall 95%, faithfulness 100%,
  expected-term hit 90% on the latest run; one known citation miss is documented in the report.
