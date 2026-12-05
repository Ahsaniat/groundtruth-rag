export interface DocumentStatus {
  slug: string;
  title: string;
  sourcePath: string;
  contentHash: string;
  updatedAt: string;
  chunkCount: number;
}

export interface IngestRun {
  id: number;
  startedAt: string;
  finishedAt: string;
  statsJson: string;
}

export interface IngestStatus {
  documentCount: number;
  chunkCount: number;
  documents: DocumentStatus[];
  lastRun: IngestRun | null;
}

export interface IngestStats {
  documentsScanned: number;
  inserted: number;
  updated: number;
  skipped: number;
  chunksWritten: number;
  durationMs: number;
  embeddingModel: string;
}

export interface Meta {
  service: string;
  embeddingModel: string;
  embeddingMode: string;
  embeddingDimension: number;
  answerMode: string;
  llmConfigured: boolean;
  topK: number;
  documentCount: number;
  chunkCount: number;
}

export interface Citation {
  chunkId: string;
  docSlug: string;
  docTitle: string;
  heading: string | null;
  score: number;
  snippet: string;
}

export interface SentenceCheck {
  sentence: string;
  supported: boolean;
  support: number;
  citationIds: string[];
  note: string;
}

export interface VerifierReport {
  allSupported: boolean;
  faithfulness: number;
  unsupportedCount: number;
  sentences: SentenceCheck[];
}

export interface RetrievedChunk {
  chunkId: string;
  docSlug: string;
  docTitle: string;
  heading: string | null;
  ordinal: number;
  content: string;
  vectorScore: number;
  lexicalScore: number;
  vectorRank: number;
  lexicalRank: number;
  fusedScore: number;
  rerankScore: number;
}

export interface RetrievalSummary {
  candidates: number;
  topK: number;
  chunks: RetrievedChunk[];
}

export interface AskResponse {
  question: string;
  answer: string;
  citations: Citation[];
  verifier: VerifierReport;
  retrieval: RetrievalSummary;
  latencyMs: number;
}

export interface EvalMetrics {
  questions: number;
  topK: number;
  retrievalRecall: number;
  citationRecall: number;
  faithfulness: number;
  termHitRate: number;
  meanLatencyMs: number;
}

export interface QuestionResult {
  id: string;
  question: string;
  retrievalHit: boolean;
  citationHit: boolean;
  termHit: boolean;
  faithfulness: number;
  retrievedDocs: string[];
  citedDocs: string[];
  latencyMs: number;
}

export interface EvalReport {
  runId: string;
  generatedAt: string;
  metrics: EvalMetrics;
  questions: QuestionResult[];
  markdown: string;
}

export interface EvalRunSummary {
  id: string;
  createdAt: string;
  topK: number;
  metrics: EvalMetrics;
}

export interface EvalRun {
  id: string;
  createdAt: string;
  topK: number;
  metrics: EvalMetrics;
  reportMd: string;
}
