import { FormEvent, useState } from "react";
import { api } from "../api";
import type { AskResponse, Citation } from "../types";
import { Badge, Button, Card, ErrorNote, Spinner, pct } from "./ui";

const DEMO_QUESTION = "Which index does pgvector use for approximate nearest neighbour search?";

export default function AskPanel() {
  const [question, setQuestion] = useState(DEMO_QUESTION);
  const [topK, setTopK] = useState(6);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<AskResponse | null>(null);

  async function ask(event: FormEvent) {
    event.preventDefault();
    if (!question.trim()) return;
    setBusy(true);
    setError(null);
    try {
      setResult(await api.ask(question.trim(), topK));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Question failed");
    } finally {
      setBusy(false);
    }
  }

  const citationIndex = new Map<string, number>();
  result?.citations.forEach((c, i) => citationIndex.set(c.chunkId, i + 1));

  return (
    <Card
      id="ask"
      kicker="Answer with evidence"
      title="Ask the corpus"
      actions={
        result && (
          <div className="head-metrics">
            <Badge tone={result.verifier.allSupported ? "good" : "bad"}>
              {result.verifier.allSupported ? "all sentences supported" : `${result.verifier.unsupportedCount} flagged`}
            </Badge>
            <span className="muted">{result.latencyMs} ms</span>
          </div>
        )
      }
    >
      <form className="ask-form" onSubmit={ask}>
        <label className="sr-only" htmlFor="question">
          Question
        </label>
        <textarea
          id="question"
          rows={2}
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          placeholder="Ask a question the corpus should answer"
        />
        <div className="ask-controls">
          <label className="inline-label">
            top-k
            <select value={topK} onChange={(e) => setTopK(Number(e.target.value))}>
              {[3, 4, 5, 6, 8, 10].map((k) => (
                <option key={k} value={k}>
                  {k}
                </option>
              ))}
            </select>
          </label>
          <Button type="submit" busy={busy}>
            Ask
          </Button>
        </div>
      </form>

      {error && <ErrorNote message={error} />}
      {busy && <Spinner label="Retrieving, answering and verifying" />}

      {result && !busy && (
        <div className="answer" aria-live="polite">
          <div className="answer-text">
            {result.verifier.sentences.length === 0 && <p>{result.answer}</p>}
            {result.verifier.sentences.map((sentence, i) => (
              <p key={i} className={sentence.supported ? "sentence good" : "sentence bad"}>
                {sentence.sentence}{" "}
                {sentence.citationIds.map((id) => {
                  const n = citationIndex.get(id);
                  return n ? (
                    <a key={id} className="cite-chip" href={`#citation-${n}`} title={`Citation ${n}`}>
                      {n}
                    </a>
                  ) : null;
                })}
                <span className="sentence-mark" aria-hidden="true">
                  {sentence.supported ? "✓" : "!"}
                </span>
              </p>
            ))}
          </div>

          <div className="verifier-row">
            <Badge tone={result.verifier.allSupported ? "good" : "bad"}>
              faithfulness {pct(result.verifier.faithfulness)}
            </Badge>
            <span className="muted">
              {result.retrieval.candidates} candidates → top {result.retrieval.topK} ·{" "}
              {result.retrieval.chunks.length} chunks used
            </span>
          </div>

          <h3 className="subhead">Citations</h3>
          <ol className="citations">
            {result.citations.map((citation, i) => (
              <CitationItem key={citation.chunkId} citation={citation} index={i + 1} />
            ))}
            {result.citations.length === 0 && <li className="muted">No citations returned.</li>}
          </ol>

          <details className="retrieval">
            <summary>Retrieval detail ({result.retrieval.chunks.length} chunks)</summary>
            <table>
              <thead>
                <tr>
                  <th>#</th>
                  <th>Document / section</th>
                  <th>Vector</th>
                  <th>Lexical</th>
                  <th>Rerank</th>
                </tr>
              </thead>
              <tbody>
                {result.retrieval.chunks.map((chunk, i) => (
                  <tr key={chunk.chunkId}>
                    <td>{i + 1}</td>
                    <td>
                      <span className="doc-title">{chunk.docTitle}</span>
                      <span className="doc-meta">
                        {chunk.heading && chunk.heading !== chunk.docTitle ? chunk.heading : "n/a"}
                      </span>
                    </td>
                    <td className="num">{chunk.vectorScore.toFixed(3)}</td>
                    <td className="num">{chunk.lexicalScore.toFixed(3)}</td>
                    <td className="num">{chunk.rerankScore.toFixed(4)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </details>
        </div>
      )}
    </Card>
  );
}

function CitationItem({ citation, index }: { citation: Citation; index: number }) {
  return (
    <li id={`citation-${index}`}>
      <div className="citation-head">
        <span className="cite-chip">{index}</span>
        <span className="doc-title">{citation.docTitle}</span>
        {citation.heading && citation.heading !== citation.docTitle && (
          <span className="doc-meta">· {citation.heading}</span>
        )}
        <span className="citation-score">score {citation.score.toFixed(3)}</span>
      </div>
      <p className="snippet">{citation.snippet}</p>
      <code className="chunk-id">{citation.chunkId}</code>
    </li>
  );
}
