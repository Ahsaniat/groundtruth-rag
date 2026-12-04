import { useEffect, useState } from "react";
import { api } from "../api";
import type { EvalReport, EvalRunSummary } from "../types";
import { Badge, Button, Card, ErrorNote, Spinner, ms, pct } from "./ui";

export default function EvalPanel() {
  const [topK, setTopK] = useState(6);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [report, setReport] = useState<EvalReport | null>(null);
  const [runs, setRuns] = useState<EvalRunSummary[]>([]);

  useEffect(() => {
    api
      .runs()
      .then(setRuns)
      .catch(() => setRuns([]));
  }, []);

  async function run() {
    setBusy(true);
    setError(null);
    try {
      const result = await api.runEval(topK);
      setReport(result);
      setRuns(await api.runs());
    } catch (e) {
      setError(e instanceof Error ? e.message : "Evaluation failed");
    } finally {
      setBusy(false);
    }
  }

  return (
    <Card
      id="evaluate"
      kicker="Regression harness"
      title="Evaluation"
      className="eval-card"
      actions={
        <div className="head-metrics">
          <label className="inline-label">
            top-k
            <select value={topK} onChange={(e) => setTopK(Number(e.target.value))}>
              {[4, 6, 8, 10].map((k) => (
                <option key={k} value={k}>
                  {k}
                </option>
              ))}
            </select>
          </label>
          <Button busy={busy} onClick={run}>
            Run 20 gold questions
          </Button>
        </div>
      }
    >
      {error && <ErrorNote message={error} />}
      {busy && <Spinner label="Running gold questions and writing the report" />}

      {report && !busy && (
        <>
          <div className="metric-grid">
            <Metric label="Retrieval recall" value={pct(report.metrics.retrievalRecall)} hint={`@${report.metrics.topK}`} />
            <Metric label="Citation recall" value={pct(report.metrics.citationRecall)} hint="cites a gold doc" />
            <Metric label="Faithfulness" value={pct(report.metrics.faithfulness)} hint="sentence support" />
            <Metric label="Expected term" value={pct(report.metrics.termHitRate)} hint="answer contains gold term" />
            <Metric label="Mean latency" value={ms(report.metrics.meanLatencyMs)} hint="retrieve + answer + verify" />
          </div>

          <div className="eval-actions">
            <a className="btn btn-ghost" href={api.reportUrl(report.runId)} download={`groundtruth-eval-${report.runId}.md`}>
              Download Markdown report
            </a>
            <span className="muted">
              run <code>{report.runId.slice(0, 8)}</code> ·{" "}
              {new Date(report.generatedAt).toLocaleString()}
            </span>
          </div>

          <div className="table-wrap">
            <table className="eval-table">
              <thead>
                <tr>
                  <th>#</th>
                  <th>Question</th>
                  <th>Retrieval</th>
                  <th>Citation</th>
                  <th>Faithful</th>
                </tr>
              </thead>
              <tbody>
                {report.questions.map((q, i) => (
                  <tr key={q.id}>
                    <td className="num">{i + 1}</td>
                    <td>{q.question}</td>
                    <td>{q.retrievalHit ? <Badge tone="good">hit</Badge> : <Badge tone="bad">miss</Badge>}</td>
                    <td>{q.citationHit ? <Badge tone="good">cited</Badge> : <Badge tone="warn">none</Badge>}</td>
                    <td className="num">{pct(q.faithfulness)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <p className="footnote">
            Document-level recall on a 20-question, self-authored gold set. It is a regression harness, not a
            public benchmark; the Markdown report states this.
          </p>
        </>
      )}

      {!report && !busy && (
        <p className="empty-state">
          Run the gold set to produce faithfulness, retrieval recall and a downloadable Markdown report.
        </p>
      )}

      {runs.length > 0 && (
        <details className="run-history">
          <summary>Previous runs ({runs.length})</summary>
          <ul>
            {runs.slice(0, 6).map((r) => (
              <li key={r.id}>
                <a href={api.reportUrl(r.id)} download={`groundtruth-eval-${r.id}.md`}>
                  {new Date(r.createdAt).toLocaleString()}
                </a>
                <span className="doc-meta">
                  recall {pct(r.metrics.retrievalRecall)} · faithfulness {pct(r.metrics.faithfulness)} · top-{r.topK}
                </span>
              </li>
            ))}
          </ul>
        </details>
      )}
    </Card>
  );
}

function Metric({ label, value, hint }: { label: string; value: string; hint: string }) {
  return (
    <div className="metric">
      <span className="stat-label">{label}</span>
      <span className="metric-value">{value}</span>
      <span className="stat-hint">{hint}</span>
    </div>
  );
}
