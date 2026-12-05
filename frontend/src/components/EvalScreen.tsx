import { useEffect, useRef, useState } from "react";
import { api } from "../api";
import type { EvalMetrics, EvalRunSummary, IngestStatus, Meta } from "../types";
import {
  ErrorNote,
  Loading,
  Mark,
  PlayIcon,
  formatUtc,
  ms,
  pct
} from "./shared";

interface TableQuestion {
  id: string;
  question: string;
  retrievalHit: boolean;
  citationHit: boolean;
  termHit: boolean | null;
  faithfulness: number;
}

interface EvalView {
  runId: string;
  generatedAt: string;
  metrics: EvalMetrics;
  questions: TableQuestion[];
  stored: boolean;
}

function parseStoredQuestions(markdown: string): TableQuestion[] {
  const questions: TableQuestion[] = [];
  for (const raw of markdown.split("\n")) {
    const line = raw.trim();
    if (!line.startsWith("|")) continue;
    const normalized = line.replace(/\\\|/g, "\u0000");
    const cells = normalized
      .split("|")
      .slice(1, -1)
      .map((cell) => cell.trim().replace(/\u0000/g, "|"));
    if (cells.length < 6 || !/^\d+$/.test(cells[0])) continue;
    const faithfulness = Number.parseFloat(cells[4].replace("%", "")) / 100;
    if (!Number.isFinite(faithfulness)) continue;
    questions.push({
      id: `q${cells[0].padStart(2, "0")}`,
      question: cells[1],
      retrievalHit: cells[2] === "yes",
      citationHit: cells[3] === "yes",
      termHit: null,
      faithfulness
    });
  }
  return questions;
}

export default function EvalScreen({
  meta,
  status
}: {
  meta: Meta | null;
  status: IngestStatus | null;
}) {
  const [topK, setTopK] = useState(6);
  const [busy, setBusy] = useState(false);
  const [historyLoading, setHistoryLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [report, setReport] = useState<EvalView | null>(null);
  const [runs, setRuns] = useState<EvalRunSummary[]>([]);
  const topKInitialised = useRef(false);
  const userRan = useRef(false);

  useEffect(() => {
    if (meta && !topKInitialised.current) {
      setTopK(meta.topK);
      topKInitialised.current = true;
    }
  }, [meta]);

  useEffect(() => {
    let cancelled = false;
    api
      .runs()
      .then(async (list) => {
        if (cancelled) return;
        setRuns(list);
        if (userRan.current || list.length === 0) {
          setHistoryLoading(false);
          return;
        }
        try {
          const stored = await api.run(list[0].id);
          if (cancelled || userRan.current) return;
          setReport({
            runId: stored.id,
            generatedAt: stored.createdAt,
            metrics: stored.metrics,
            questions: parseStoredQuestions(stored.reportMd),
            stored: true
          });
        } catch (e) {
          if (!cancelled) {
            setError(e instanceof Error ? e.message : "Could not load the latest stored run");
          }
        } finally {
          if (!cancelled) setHistoryLoading(false);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setRuns([]);
          setHistoryLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, []);

  async function run() {
    userRan.current = true;
    setHistoryLoading(false);
    setBusy(true);
    setError(null);
    try {
      const result = await api.runEval(topK);
      setReport({
        runId: result.runId,
        generatedAt: result.generatedAt,
        metrics: result.metrics,
        questions: result.questions.map((question) => ({
          id: question.id,
          question: question.question,
          retrievalHit: question.retrievalHit,
          citationHit: question.citationHit,
          termHit: question.termHit,
          faithfulness: question.faithfulness
        })),
        stored: false
      });
      setRuns(await api.runs());
    } catch (e) {
      setError(e instanceof Error ? e.message : "The evaluation failed");
    } finally {
      setBusy(false);
    }
  }

  const misses =
    report?.questions.filter(
      (question) =>
        !question.retrievalHit || !question.citationHit || question.termHit === false
    ) ?? [];
  const hasUnknownTerm = report?.questions.some((question) => question.termHit === null) ?? false;

  const corpusLabel = meta
    ? `${meta.documentCount} docs / ${meta.chunkCount} chunks`
    : status
      ? `${status.documentCount} docs / ${status.chunkCount} chunks`
      : "n/a";

  return (
    <section className="screen s-eval" aria-labelledby="eval-title">
      <div className="opening">
        <div className="lead-col">
          <p className="kicker">
            <b>03</b> / Evaluation
          </p>
          <h1 id="eval-title">
            {report ? (
              <>
                {report.metrics.questions} questions, <span className="thin">one run.</span>
              </>
            ) : (
              "The gold set."
            )}
          </h1>
          <p className="standfirst">
            A fixed gold set, run against the top-k you choose. Retrieval, citation, faithfulness and
            expected terms, on the same harness after every change.
          </p>
          <div className="actionline">
            <button className="btn" type="button" data-testid="eval-button" onClick={run} disabled={busy}>
              {busy ? "Running the gold set" : "Run the gold set"} <PlayIcon />
            </button>
            <span className="select">
              <label htmlFor="eval-k">top-k</label>
              <select
                id="eval-k"
                value={topK}
                onChange={(event) => {
                  topKInitialised.current = true;
                  setTopK(Number(event.target.value));
                }}
              >
                {[4, 6, 8, 10].map((value) => (
                  <option key={value} value={value}>
                    {value}
                  </option>
                ))}
              </select>
            </span>
            {report && (
              <a
                className="quiet"
                data-testid="report-link"
                href={api.reportUrl(report.runId)}
                download={`groundtruth-eval-${report.runId}.md`}
              >
                Download report
              </a>
            )}
          </div>
        </div>

        <aside className="margin-col margin-note" aria-label="Run note">
          <b>{report ? `Run ${report.runId.slice(0, 8)}` : "Run note"}</b>
          {report ? (
            <>
              <p>
                Generated {formatUtc(report.generatedAt)}. {report.metrics.questions} questions, top-k{" "}
                {report.metrics.topK}, {ms(report.metrics.meanLatencyMs)} mean latency.
              </p>
              <div className="num-line">
                {corpusLabel}
                <br />
                {meta?.answerMode === "llm" ? "LLM answerer" : "extractive answerer"}
                <br />
                lexical verifier
              </div>
            </>
          ) : (
            <p>Run the gold set to produce faithfulness, retrieval recall and a downloadable report.</p>
          )}
        </aside>
      </div>

      {error && <ErrorNote message={error} />}
      {busy && <Loading label="Running twenty gold questions and writing the report" />}
      {historyLoading && !busy && !report && <Loading label="Loading the latest stored run" />}

      {!busy && !historyLoading && !report && (
        <p className="empty-note">
          Run the gold set to see the scoreline and every question result. Nothing is shown before the run.
        </p>
      )}

      {report && !busy && (
        <>
          <div className="scoreline" data-testid="metrics">
            <div className="score">
              <b>{pct(report.metrics.retrievalRecall)}</b>
              <span>retrieval recall</span>
              <small>at k = {report.metrics.topK}, document level</small>
            </div>
            <div className={report.metrics.citationRecall < 1 ? "score attention" : "score"}>
              <b>{pct(report.metrics.citationRecall)}</b>
              <span>citation recall</span>
              <small>
                {Math.round(report.metrics.citationRecall * report.metrics.questions)} of{" "}
                {report.metrics.questions} questions
              </small>
            </div>
            <div className="score">
              <b>{pct(report.metrics.faithfulness)}</b>
              <span>faithfulness</span>
              <small>sentence support</small>
            </div>
            <div className={report.metrics.termHitRate < 1 ? "score attention" : "score"}>
              <b>{pct(report.metrics.termHitRate)}</b>
              <span>expected term</span>
              <small>
                {Math.round((1 - report.metrics.termHitRate) * report.metrics.questions)} question
                {Math.round((1 - report.metrics.termHitRate) * report.metrics.questions) === 1 ? "" : "s"} missed
              </small>
            </div>
            <div className="score">
              <b>{ms(report.metrics.meanLatencyMs)}</b>
              <span>mean latency</span>
              <small>retrieve, answer, verify</small>
            </div>
          </div>

          <h2 className="sr-only">Evaluation report</h2>
          <div className="report">
            <div className="report-main">
              <div className="list-head">
                <span>The {report.metrics.questions}</span>
                <span>one row per question</span>
              </div>
              <div
                className="eval-table-wrap"
                role="region"
                aria-label="Evaluation questions"
                tabIndex={0}
              >
                <table className="eval-table">
                  <caption className="sr-only">Per-question evaluation results</caption>
                <thead>
                  <tr>
                    <th scope="col">#</th>
                    <th scope="col">Question</th>
                    <th scope="col">Ret</th>
                    <th scope="col">Cite</th>
                    <th scope="col">Term</th>
                    <th scope="col">Faithful</th>
                  </tr>
                </thead>
                <tbody>
                  {report.questions.map((question, index) => {
                    const missed =
                      !question.retrievalHit ||
                      !question.citationHit ||
                      question.termHit === false;
                    return (
                      <tr key={question.id} className={missed ? "miss" : undefined}>
                        <td className="num">{index + 1}</td>
                        <td>{question.question}</td>
                        <td>
                          <Mark ok={question.retrievalHit} label="retrieval" />
                        </td>
                        <td>
                          <Mark ok={question.citationHit} label="citation" />
                        </td>
                        <td>
                          {question.termHit === null ? (
                            <span className="mk na">n/a</span>
                          ) : (
                            <Mark ok={question.termHit} label="term" />
                          )}
                        </td>
                        <td className="num">{question.faithfulness.toFixed(3)}</td>
                      </tr>
                    );
                  })}
                  </tbody>
                </table>
              </div>
              <div className="note-strip">
                <span>
                  <b>ret</b> supporting document in top-k
                </span>
                <span>
                  <b>cite</b> answer cites a gold document
                </span>
                <span>
                  <b>term</b> gold term present
                </span>
              </div>
            </div>

            <aside className="report-side">
              <div className="side-block">
                <h3>
                  {misses.length === 0
                    ? hasUnknownTerm
                      ? "No retrieval or citation misses"
                      : "No misses in this run"
                    : `${misses.length} miss${misses.length === 1 ? "" : "es"}, named`}
                </h3>
                {misses.length > 0 ? (
                  <ul className="miss-list">
                    {misses.map((question) => {
                      const failed = [
                        !question.retrievalHit && "retrieval",
                        !question.citationHit && "citation",
                        question.termHit === false && "term"
                      ].filter(Boolean) as string[];
                      return (
                        <li key={question.id}>
                          <b>
                            {question.id} / {failed.join(" + ")}
                          </b>
                          <br />
                          {question.question}
                        </li>
                      );
                    })}
                  </ul>
                ) : hasUnknownTerm ? (
                  <p>
                    Term checks are not stored in the saved report; retrieval and citation checks have
                    no misses.
                  </p>
                ) : (
                  <p>Every question hit its retrieval, citation and expected-term check.</p>
                )}
                {misses.length > 0 && (
                  <p>Nothing is hidden to make the score look round: every miss is in the table and the report.</p>
                )}
              </div>
              <div className="side-block">
                <h3>What it does not prove</h3>
                <p>
                  Recall is document-level: a hit means any chunk from a gold document reached the top-k.
                  The verifier is lexical, not an NLI model. The extractive answerer makes faithfulness
                  high by construction.
                </p>
              </div>
              <div className="side-block">
                <h3>The run</h3>
                <div className="runmeta">
                  run <b>{report.runId.slice(0, 8)}</b>
                  <br />
                  generated <b>{formatUtc(report.generatedAt)}</b>
                  <br />
                  questions <b>{report.metrics.questions}</b>
                  <br />
                  top-k <b>{report.metrics.topK}</b>
                  <br />
                  corpus <b>{corpusLabel}</b>
                  <br />
                  runs recorded <b>{runs.length}</b>
                </div>
                {report.stored && (
                  <p>
                    Loaded from the saved run. Per-question term checks are not stored, so those cells
                    show n/a.
                  </p>
                )}
              </div>
            </aside>
          </div>
        </>
      )}

      <footer className="colophon">
        <span>A regression harness, not a public benchmark</span>
        <span>The Markdown report states the same caveats on its first page.</span>
      </footer>
    </section>
  );
}
