import type {
  AskResponse,
  EvalReport,
  EvalRun,
  EvalRunSummary,
  IngestStats,
  IngestStatus,
  Meta
} from "./types";

const BASE = "/api";

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(`${BASE}${path}`, {
    ...init,
    headers: { "Content-Type": "application/json", ...(init?.headers ?? {}) }
  });
  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    try {
      const body = (await response.json()) as { message?: string };
      if (body.message) message = body.message;
    } catch {
      /* keep the status message */
    }
    throw new Error(message);
  }
  return (await response.json()) as T;
}

export const api = {
  meta: () => request<Meta>("/meta"),
  status: () => request<IngestStatus>("/ingest/status"),
  ingest: () => request<IngestStats>("/ingest", { method: "POST" }),
  ask: (question: string, topK: number) =>
    request<AskResponse>("/ask", {
      method: "POST",
      body: JSON.stringify({ question, topK })
    }),
  runEval: (topK: number) =>
    request<EvalReport>("/eval/run", {
      method: "POST",
      body: JSON.stringify({ topK })
    }),
  runs: () => request<EvalRunSummary[]>("/eval/runs"),
  run: (runId: string) => request<EvalRun>(`/eval/runs/${runId}`),
  reportUrl: (runId: string) => `${BASE}/eval/runs/${runId}/report`
};
