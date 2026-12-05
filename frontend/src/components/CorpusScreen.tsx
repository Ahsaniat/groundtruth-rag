import { useState } from "react";
import { api } from "../api";
import type { IngestStatus, Meta } from "../types";
import { ErrorNote, Loading, RefreshIcon, formatUtc, parseIngestStats, shortHash } from "./shared";

export default function CorpusScreen({
  status,
  meta,
  onRefresh
}: {
  status: IngestStatus | null;
  meta: Meta | null;
  onRefresh: () => Promise<void>;
}) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [note, setNote] = useState<string | null>(null);

  const last = status?.lastRun;
  const stats = parseIngestStats(last?.statsJson);

  async function reindex() {
    setBusy(true);
    setError(null);
    setNote(null);
    try {
      const result = await api.ingest();
      await onRefresh();
      setNote(
        `Re-index complete: ${result.inserted} inserted, ${result.updated} updated, ` +
          `${result.skipped} unchanged, ${result.chunksWritten} chunks written in ${result.durationMs} ms.`
      );
    } catch (e) {
      setError(e instanceof Error ? e.message : "The re-index failed");
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="screen s-ingest" aria-labelledby="corpus-title">
      <div className="opening">
        <div className="lead-col">
          <p className="kicker">
            <b>02</b> / The corpus
          </p>
          <h1 id="corpus-title">
            {status ? (
              <>
                {status.documentCount} documents, <span className="thin">{status.chunkCount} chunks.</span>
              </>
            ) : (
              "The corpus."
            )}
          </h1>
          <p className="standfirst">
            A re-index skips any file whose content hash has not changed. The register below is the whole
            corpus, not a sample.
          </p>
          <div className="actionline">
            <button
              className="btn"
              type="button"
              data-testid="ingest-button"
              onClick={reindex}
              disabled={busy}
            >
              {busy ? "Re-indexing the corpus" : "Re-index the corpus"} <RefreshIcon />
            </button>
            <a className="quiet" href="#last-run">
              Read the last run
            </a>
          </div>
        </div>

        <aside className="margin-col margin-note" aria-label="Ingest note">
          <b>{last ? `Run ${last.id}` : "Last run"}</b>
          {last ? (
            <>
              <p>{formatUtc(last.finishedAt)}.</p>
              <div className="num-line">
                {stats?.durationMs !== undefined ? `${stats.durationMs} ms` : "duration n/a"}
                <br />
                {stats?.inserted ?? "n/a"} inserted / {stats?.skipped ?? "n/a"} skipped
                <br />
                {stats?.chunksWritten ?? "n/a"} chunks written
              </div>
            </>
          ) : (
            <p>No run recorded yet. Re-index to create the first one.</p>
          )}
        </aside>
      </div>

      {error && <ErrorNote message={error} />}
      {busy && <Loading label="Hashing, embedding and writing the corpus" />}
      {note && (
        <p className="note" role="status">
          {note}
        </p>
      )}

      <h2 className="sr-only">Corpus register and last run</h2>
      <div className="countband">
        <div className="count">
          <b data-testid="doc-count">{status?.documentCount ?? "n/a"}</b>
          <span>documents</span>
          <small>seed corpus</small>
        </div>
        <div className="count">
          <b>{status?.chunkCount ?? "n/a"}</b>
          <span>chunks</span>
          <small>heading aware</small>
        </div>
        <div className="count">
          <b>{meta?.embeddingDimension ?? "n/a"}</b>
          <span>embedding dims</span>
          <small>{meta?.embeddingModel ?? "model n/a"}</small>
        </div>
        <div className="count">
          <b className="word">{meta?.answerMode ?? "n/a"}</b>
          <span>answer mode</span>
          <small>{meta?.llmConfigured ? "LLM configured" : "extractive baseline"}</small>
        </div>
      </div>

      <div className="contents">
        <div className="contents-main">
          <div className="list-head">
            <span>The register</span>
            <span>{status?.documents.length ?? 0} entries</span>
          </div>
          {status?.documents.map((document, index) => (
            <div className="doc" key={document.slug}>
              <span className="n">{String(index + 1).padStart(2, "0")}</span>
              <span className="t">{document.title}</span>
              <span className="c">
                {document.chunkCount} chunk{document.chunkCount === 1 ? "" : "s"}
              </span>
              <span className="h" title={`Updated ${formatUtc(document.updatedAt)}`}>
                {shortHash(document.contentHash)}
              </span>
            </div>
          ))}
          {!status?.documents.length && <p className="empty-note">Nothing ingested yet.</p>}
        </div>

        <aside className="contents-side">
          <div className="side-block" id="last-run">
            <h3>{last ? `Run ${last.id} / ${formatUtc(last.finishedAt)}` : "Last run"}</h3>
            {last ? (
              <dl>
                <dt>duration</dt>
                <dd>{stats?.durationMs !== undefined ? `${stats.durationMs} ms` : "n/a"}</dd>
                <dt>inserted</dt>
                <dd>{stats?.inserted ?? "n/a"}</dd>
                <dt>updated</dt>
                <dd>{stats?.updated ?? "n/a"}</dd>
                <dt>skipped</dt>
                <dd>{stats?.skipped ?? "n/a"}</dd>
                <dt>chunks written</dt>
                <dd>{stats?.chunksWritten ?? "n/a"}</dd>
              </dl>
            ) : (
              <p>No run recorded yet.</p>
            )}
            <p>Unchanged files cost one hash and no writes.</p>
          </div>
          <div className="side-block">
            <h3>What is stored</h3>
            <p>
              Heading-aware chunks, each with a content hash and a {meta?.embeddingDimension ?? "n/a"}
              -dimension vector. PostgreSQL holds the rows; pgvector holds the vectors beside them.
            </p>
          </div>
          <div className="side-block">
            <h3>Embedding</h3>
            <p>
              {meta?.embeddingModel ?? "Model not reported"} via{" "}
              {meta?.embeddingMode === "http" ? "the embedding service" : "the local hash embedder"}.
            </p>
          </div>
        </aside>
      </div>

      <footer className="colophon">
        <span>Ingest runs are append-only.</span>
        <span>Unchanged files are skipped by content hash; changed files replace their chunks.</span>
      </footer>
    </section>
  );
}
