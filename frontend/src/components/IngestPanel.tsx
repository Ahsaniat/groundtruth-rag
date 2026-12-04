import { useState } from "react";
import { api } from "../api";
import type { IngestStatus, Meta } from "../types";
import { Badge, Button, Card, ErrorNote, Stat } from "./ui";

export default function IngestPanel(props: {
  status: IngestStatus | null;
  meta: Meta | null;
  onRefresh: () => Promise<void>;
}) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [note, setNote] = useState<string | null>(null);

  const last = props.status?.lastRun;
  let lastStats: { inserted?: number; updated?: number; skipped?: number; chunksWritten?: number; durationMs?: number } | null = null;
  if (last) {
    try {
      lastStats = JSON.parse(last.statsJson);
    } catch {
      lastStats = null;
    }
  }

  async function reindex() {
    setBusy(true);
    setError(null);
    setNote(null);
    try {
      const stats = await api.ingest();
      await props.onRefresh();
      setNote(
        `Re-index complete: ${stats.inserted} inserted, ${stats.updated} updated, ` +
          `${stats.skipped} unchanged, ${stats.chunksWritten} chunks written in ${stats.durationMs} ms.`
      );
    } catch (e) {
      setError(e instanceof Error ? e.message : "Ingest failed");
    } finally {
      setBusy(false);
    }
  }

  return (
    <Card
      id="ingest"
      kicker="Corpus"
      title="Ingestion status"
      actions={
        <Button variant="ghost" busy={busy} onClick={reindex}>
          Re-index
        </Button>
      }
    >
      <div className="stat-row">
        <Stat label="Documents" value={props.status?.documentCount ?? "n/a"} />
        <Stat label="Chunks" value={props.status?.chunkCount ?? "n/a"} />
        <Stat
          label="Embedding"
          value={props.meta ? `${props.meta.embeddingDimension}d` : "n/a"}
          hint={props.meta?.embeddingMode === "http" ? "service" : "local hash"}
        />
      </div>

      {note && <p className="note good">{note}</p>}
      {error && <ErrorNote message={error} />}

      <details className="doc-list">
        <summary>
          Documents{" "}
          <span className="muted">
            {lastStats
              ? `· last run +${lastStats.inserted ?? 0} / ~${lastStats.updated ?? 0} / =${lastStats.skipped ?? 0} in ${lastStats.durationMs ?? 0} ms`
              : ""}
          </span>
        </summary>
        <ul>
          {props.status?.documents.map((doc) => (
            <li key={doc.slug}>
              <span className="doc-title">{doc.title}</span>
              <span className="doc-meta">
                {doc.chunkCount} chunks · {doc.contentHash.slice(0, 8)}
              </span>
            </li>
          ))}
          {!props.status?.documents.length && <li className="muted">Nothing ingested yet.</li>}
        </ul>
      </details>

      <p className="footnote">
        Idempotent: an unchanged document is skipped by content hash.{" "}
        {props.meta?.llmConfigured ? (
          <Badge tone="good">LLM answers on</Badge>
        ) : (
          <Badge tone="neutral">extractive answers</Badge>
        )}
      </p>
    </Card>
  );
}
