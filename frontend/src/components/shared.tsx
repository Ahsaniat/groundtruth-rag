export interface IngestStatsFields {
  documentsScanned?: number;
  inserted?: number;
  updated?: number;
  skipped?: number;
  chunksWritten?: number;
  durationMs?: number;
  embeddingModel?: string;
}

export function ErrorNote({ message }: { message: string }) {
  return (
    <p className="error-note" role="alert">
      {message}
    </p>
  );
}

export function Loading({ label }: { label: string }) {
  return (
    <div className="loading" role="status" aria-live="polite">
      <span className="loading-mark" aria-hidden="true" />
      <span>{label}</span>
    </div>
  );
}

export function pct(value: number, digits = 0): string {
  return `${(value * 100).toFixed(digits)}%`;
}

export function ms(value: number): string {
  return `${Math.round(value)} ms`;
}

export function formatUtc(value: string | null | undefined): string {
  if (!value) return "n/a";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "n/a";
  const formatted = new Intl.DateTimeFormat("en-GB", {
    day: "numeric",
    month: "long",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
    timeZone: "UTC"
  }).format(date);
  return `${formatted} UTC`;
}

export function formatDay(value: Date): string {
  return new Intl.DateTimeFormat("en-GB", {
    day: "numeric",
    month: "long",
    year: "numeric"
  }).format(value);
}

export function parseIngestStats(json: string | null | undefined): IngestStatsFields | null {
  if (!json) return null;
  try {
    const parsed: unknown = JSON.parse(json);
    if (!parsed || typeof parsed !== "object") return null;
    return parsed as IngestStatsFields;
  } catch {
    return null;
  }
}

export function shortHash(value: string): string {
  return value.slice(0, 8);
}

export function Mark({ ok, label }: { ok: boolean; label: string }) {
  return (
    <span className={ok ? "mk pass" : "mk fail"} aria-label={`${label}: ${ok ? "hit" : "miss"}`}>
      <i aria-hidden="true" />
      <span className="mark-text">{ok ? "hit" : "miss"}</span>
    </span>
  );
}

export function Arrow() {
  return (
    <svg viewBox="0 0 16 16" fill="none" stroke="currentColor" strokeWidth="1.4" aria-hidden="true">
      <path d="M2 8h11M9 4l4 4-4 4" />
    </svg>
  );
}

export function RefreshIcon() {
  return (
    <svg viewBox="0 0 16 16" fill="none" stroke="currentColor" strokeWidth="1.4" aria-hidden="true">
      <path d="M13 8a5 5 0 1 1-1.6-3.7M13 2v3.3h-3.3" />
    </svg>
  );
}

export function PlayIcon() {
  return (
    <svg viewBox="0 0 16 16" fill="none" stroke="currentColor" strokeWidth="1.4" aria-hidden="true">
      <path d="M4 2l9 6-9 6V2z" />
    </svg>
  );
}

