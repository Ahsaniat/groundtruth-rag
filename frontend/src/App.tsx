import { useCallback, useEffect, useState } from "react";
import { api } from "./api";
import type { IngestStatus, Meta } from "./types";
import AskScreen from "./components/AskScreen";
import CorpusScreen from "./components/CorpusScreen";
import EvalScreen from "./components/EvalScreen";
import { ErrorNote, formatDay } from "./components/shared";

type Screen = "ask" | "corpus" | "eval";

const NAV: { id: Screen; label: string; testId: string }[] = [
  { id: "ask", label: "Ask", testId: "nav-ask" },
  { id: "corpus", label: "Corpus", testId: "nav-corpus" },
  { id: "eval", label: "Evaluation", testId: "nav-eval" }
];

export default function App() {
  const [screen, setScreen] = useState<Screen>("ask");
  const [meta, setMeta] = useState<Meta | null>(null);
  const [status, setStatus] = useState<IngestStatus | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  const refresh = useCallback(async () => {
    try {
      const [nextMeta, nextStatus] = await Promise.all([api.meta(), api.status()]);
      setMeta(nextMeta);
      setStatus(nextStatus);
      setError(null);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Cannot reach the API");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  const online = Boolean(meta) && !error;

  return (
    <div className="shell">
      <a className="skip" href="#main">
        Skip to content
      </a>

      <header className="masthead">
        <div className="masthead-in">
          <div className="wordmark">
            <b>GroundTruth</b>
            <span>Field notes</span>
          </div>
          <nav className="nav" aria-label="Sections">
            {NAV.map((item) => (
              <button
                key={item.id}
                type="button"
                data-testid={item.testId}
                className={screen === item.id ? "current" : undefined}
                aria-current={screen === item.id ? "page" : undefined}
                onClick={() => setScreen(item.id)}
              >
                {item.label}
              </button>
            ))}
          </nav>
          <div className="mast-meta" aria-live="polite">
            <i className={online ? "on" : "off"} aria-hidden="true" />
            <b>{loading ? "Connecting" : online ? "API online" : "API offline"}</b>
            {meta && (
              <span className="extra">
                {" "}
                / {meta.documentCount} docs / {meta.chunkCount} chunks
              </span>
            )}
          </div>
        </div>
        <div className="issue">
          <span>{formatDay(new Date())}</span>
          <span>Local stack / extractive answers / CC0 corpus</span>
        </div>
      </header>
      <div className="rule" />

      <main id="main">
        {error && (
          <div className="main-error">
            <ErrorNote message={error} />
            <button className="quiet" type="button" onClick={refresh}>
              Retry
            </button>
          </div>
        )}

        {screen === "ask" && <AskScreen meta={meta} />}
        {screen === "corpus" && <CorpusScreen status={status} meta={meta} onRefresh={refresh} />}
        {screen === "eval" && <EvalScreen meta={meta} status={status} />}
      </main>

      <footer className="site-footer">
        <span>
          GroundTruth Phase 1 / Spring Boot 4.2 / Java 21 / PostgreSQL + pgvector / React
        </span>
        <span>Local by default. No data leaves the stack unless you configure an LLM endpoint.</span>
      </footer>
    </div>
  );
}
