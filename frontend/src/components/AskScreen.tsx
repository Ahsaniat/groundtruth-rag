import { FormEvent, useEffect, useRef, useState } from "react";
import { api } from "../api";
import type { AskResponse, Meta } from "../types";
import { Arrow, ErrorNote, Loading, shortHash } from "./shared";

const DEMO_QUESTION = "Which index does pgvector use for approximate nearest neighbour search?";

export default function AskScreen({ meta }: { meta: Meta | null }) {
  const [question, setQuestion] = useState(DEMO_QUESTION);
  const [topK, setTopK] = useState(6);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<AskResponse | null>(null);
  const topKInitialised = useRef(false);

  useEffect(() => {
    if (meta && !topKInitialised.current) {
      setTopK(meta.topK);
      topKInitialised.current = true;
    }
  }, [meta]);

  async function ask(event: FormEvent) {
    event.preventDefault();
    if (!question.trim() || busy) return;
    setBusy(true);
    setError(null);
    try {
      setResult(await api.ask(question.trim(), topK));
    } catch (e) {
      setError(e instanceof Error ? e.message : "The question failed");
    } finally {
      setBusy(false);
    }
  }

  const citationIndex = new Map<string, number>();
  result?.citations.forEach((citation, index) => citationIndex.set(citation.chunkId, index + 1));

  const supported = result?.verifier.sentences.filter((sentence) => sentence.supported).length ?? 0;
  const sentenceCount = result?.verifier.sentences.length ?? 0;

  return (
    <section className="screen s-ask" aria-labelledby="ask-title">
      <div className="opening">
        <div className="lead-col">
          <p className="kicker">
            <b>01</b> / Ask the corpus
          </p>
          <h1 id="ask-title" className="sr-only">
            Ask the corpus
          </h1>
          <label className="sr-only" htmlFor="question">
            Question
          </label>
          <textarea
            id="question"
            data-testid="question"
            className="question-input"
            rows={2}
            spellCheck={false}
            value={question}
            onChange={(event) => setQuestion(event.target.value)}
          />
          <p className="standfirst">
            Every answer sentence is checked against the chunk it cites. A supported sentence keeps its
            citation; a sentence without evidence is flagged where you read it.
          </p>
          <div className="actionline">
            <button
              className="btn"
              type="button"
              data-testid="ask-button"
              onClick={ask}
              disabled={busy || !question.trim()}
            >
              {busy ? "Asking the corpus" : "Ask the corpus"} <Arrow />
            </button>
            <span className="select">
              <label htmlFor="topk">top-k</label>
              <select
                id="topk"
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
          </div>
        </div>

        <aside className="margin-col margin-note" aria-label="Run note">
          <b>About this run</b>
          {result ? (
            <>
              <p>
                {sentenceCount} sentence{sentenceCount === 1 ? "" : "s"}, {result.citations.length}{" "}
                citation{result.citations.length === 1 ? "" : "s"}, {result.verifier.unsupportedCount}{" "}
                flagged. {meta?.answerMode === "llm" ? "LLM answerer" : "Extractive baseline"}.
              </p>
              <div className="num-line">
                {result.latencyMs} ms end to end
                <br />
                {result.retrieval.candidates} candidates / {result.retrieval.topK} kept
                <br />
                faithfulness {result.verifier.faithfulness.toFixed(3)}
              </div>
            </>
          ) : (
            <>
              <p>Ask the corpus to see the verifier, the cited passages and the retrieval trace.</p>
              <div className="num-line">
                {meta ? `${meta.documentCount} documents / ${meta.chunkCount} chunks` : "Connecting to the corpus"}
                <br />
                {meta?.embeddingModel ?? "embedding model n/a"}
              </div>
            </>
          )}
        </aside>
      </div>

      {error && <ErrorNote message={error} />}
      {busy && <Loading label="Retrieving, answering and verifying" />}

      {!busy && !result && (
        <p className="empty-note">
          Ask a question to see the answer sentence by sentence, with its receipts.
        </p>
      )}

      {result && !busy && (
        <div className="ask-body" data-testid="answer" aria-live="polite">
          <div className="sentence-set">
            <div className="set-head">
              <h2>
                The answer <span>with its receipts</span>
              </h2>
              <div
                className={result.verifier.unsupportedCount > 0 ? "verdict flagged" : "verdict"}
                data-testid="verdict"
              >
                {sentenceCount > 0
                  ? `${supported} of ${sentenceCount} supported / ${result.verifier.unsupportedCount} flagged`
                  : result.verifier.allSupported
                    ? "all sentences supported"
                    : `${result.verifier.unsupportedCount} flagged`}
              </div>
            </div>

            {sentenceCount === 0 && <p className="sentence-text">{result.answer}</p>}

            {result.verifier.sentences.map((sentence, index) => (
              <article
                className={sentence.supported ? "sentence" : "sentence flagged"}
                key={`${sentence.sentence.slice(0, 40)}-${index}`}
              >
                <p className="text">
                  {sentence.sentence}
                  {sentence.citationIds.map((id) => {
                    const number = citationIndex.get(id);
                    return number ? (
                      <a
                        key={id}
                        className="cite"
                        href={`#ev-${number}`}
                        aria-label={`Citation ${number}`}
                      >
                        {number}
                      </a>
                    ) : null;
                  })}
                </p>
                <div className="annotation">
                  <b>
                    {sentence.supported ? "supported" : "flagged"} / {sentence.support.toFixed(3)}
                  </b>
                  <span>{sentence.note}</span>
                </div>
              </article>
            ))}
          </div>

          <div className="evidence-band" data-testid="evidence">
            <div className="evidence-head">
              <h2>Evidence</h2>
              <span>
                {result.citations.length} cited passage{result.citations.length === 1 ? "" : "s"}
              </span>
            </div>
            <div className="evidence-grid">
              {result.citations.map((citation, index) => (
                <article className="ev" id={`ev-${index + 1}`} key={citation.chunkId}>
                  <span className="big" aria-hidden="true">
                    {String(index + 1).padStart(2, "0")}
                  </span>
                  <h3>{citation.docTitle}</h3>
                  <p className="meta">
                    score {citation.score.toFixed(3)} / chunk {shortHash(citation.chunkId)}
                  </p>
                  <p>{citation.snippet}</p>
                  <code>{citation.chunkId}</code>
                </article>
              ))}
            </div>
            {result.citations.length === 0 && <p className="empty-note">No cited passages returned.</p>}
          </div>

          <details className="trace" open>
            <summary>
              <b>The trace</b>
              <span>{result.retrieval.chunks.length} chunks, fused and reranked</span>
            </summary>
            <div className="table-wrap">
              <table data-testid="trace-table">
                <caption className="sr-only">Retrieval trace, fused and reranked chunks</caption>
                <thead>
                  <tr>
                    <th scope="col">#</th>
                    <th scope="col">Document / section</th>
                    <th scope="col">Vector</th>
                    <th scope="col">Lexical</th>
                    <th scope="col">Rerank</th>
                  </tr>
                </thead>
                <tbody>
                  {result.retrieval.chunks.map((chunk, index) => (
                    <tr key={chunk.chunkId}>
                      <td className="num">{index + 1}</td>
                      <td className="q">
                        {chunk.docTitle}
                        {chunk.heading && chunk.heading !== chunk.docTitle ? ` / ${chunk.heading}` : ""}
                      </td>
                      <td className="num">{chunk.vectorScore.toFixed(3)}</td>
                      <td className="num">{chunk.lexicalScore.toFixed(3)}</td>
                      <td className="num">{chunk.rerankScore.toFixed(4)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </details>

          <div className="note-strip">
            <span>
              <b>{result.citations.length}</b> citations
            </span>
            <span>
              <b>{result.verifier.unsupportedCount}</b> flagged
            </span>
            <span>
              <b>{result.retrieval.candidates}</b> candidates
            </span>
            <span>
              <b>{result.retrieval.chunks.length}</b> chunks used
            </span>
            <span>
              <b>{result.latencyMs} ms</b> retrieve, answer, verify
            </span>
          </div>
        </div>
      )}

      <footer className="colophon">
        <span>
          GroundTruth / Phase 1 / {meta ? `${meta.documentCount} documents / ${meta.chunkCount} chunks` : "local corpus"}
        </span>
        <span>Local by default. Nothing leaves the stack unless an LLM endpoint is configured.</span>
      </footer>
    </section>
  );
}
