import { useCallback, useEffect, useState } from "react";
import { api } from "./api";
import type { IngestStatus, Meta } from "./types";
import AskPanel from "./components/AskPanel";
import EvalPanel from "./components/EvalPanel";
import IngestPanel from "./components/IngestPanel";
import { ErrorNote } from "./components/ui";

export default function App() {
  const [meta, setMeta] = useState<Meta | null>(null);
  const [status, setStatus] = useState<IngestStatus | null>(null);
  const [error, setError] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    const [nextMeta, nextStatus] = await Promise.all([api.meta(), api.status()]);
    setMeta(nextMeta);
    setStatus(nextStatus);
  }, []);

  useEffect(() => {
    refresh().catch((e) => setError(e instanceof Error ? e.message : "Cannot reach the API"));
  }, [refresh]);

  return (
    <div className="app">
      <header className="topbar">
        <div className="brand">
          <span className="brand-mark" aria-hidden="true">
            GT
          </span>
          <div>
            <h1>GroundTruth</h1>
            <p>Citation-grounded RAG, with a verifier and a measured gold set.</p>
          </div>
        </div>
        <nav aria-label="Sections">
          <a href="#ask">Ask</a>
          <a href="#evaluate">Evaluate</a>
          <a href="#ingest">Corpus</a>
        </nav>
      </header>

      <div className="status-strip">
        <span className="live-dot" aria-hidden="true" />
        <span>{meta ? "API online" : "Connecting"}</span>
        <span className="divider" />
        <span>
          {meta ? `${meta.documentCount} documents · ${meta.chunkCount} chunks` : "n/a"}
        </span>
        <span className="divider" />
        <span>{meta ? `embedding ${meta.embeddingModel}` : "n/a"}</span>
        <span className="divider" />
        <span>{meta ? `answers: ${meta.llmConfigured ? "LLM" : "extractive baseline"}` : "n/a"}</span>
        <span className="strip-right">
          <a href="/actuator/prometheus" target="_blank" rel="noreferrer">
            metrics
          </a>
          <a href="/actuator/health" target="_blank" rel="noreferrer">
            health
          </a>
        </span>
      </div>

      {error && <ErrorNote message={error} />}

      <main>
        <AskPanel />
        <div className="two-col">
          <IngestPanel status={status} meta={meta} onRefresh={refresh} />
          <section className="card about-card">
            <p className="kicker">How it works</p>
            <h2>Every sentence carries its evidence</h2>
            <ol className="pipeline">
              <li>
                <strong>Ingest</strong>: heading-aware chunks, embedded and upserted by content hash.
              </li>
              <li>
                <strong>Retrieve</strong>: Postgres full-text plus pgvector, fused with reciprocal rank
                fusion and reranked on query coverage.
              </li>
              <li>
                <strong>Answer</strong>: extractive baseline by default; any OpenAI-compatible model via
                <code> ANSWER_MODE=llm</code>.
              </li>
              <li>
                <strong>Verify</strong>: each sentence is checked against the chunk it cites; weak or
                uncited claims are flagged.
              </li>
              <li>
                <strong>Evaluate</strong>: 20 gold questions produce faithfulness and recall, exported as
                Markdown and JSON.
              </li>
            </ol>
          </section>
        </div>
        <EvalPanel />
      </main>

      <footer className="footer">
        <span>GroundTruth Phase 1 · Spring Boot 3 / Java 21 · PostgreSQL + pgvector · React</span>
        <span>Free and local by default. No data leaves the stack unless you configure an LLM endpoint.</span>
      </footer>
    </div>
  );
}
