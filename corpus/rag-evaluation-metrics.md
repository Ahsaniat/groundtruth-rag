# RAG Evaluation Metrics

Evaluation turns a demo into an engineering artifact. A RAG system has at least two stages that can
fail independently, so it needs at least two kinds of measurement: did retrieval find the evidence,
and did the answer stay faithful to it?

## Retrieval metrics

Recall at k measures whether relevant evidence appears in the top k results. It is the first
metric to watch, because a generator cannot use evidence that was never retrieved. Mean reciprocal
rank rewards putting the first relevant result near the top. Normalised discounted cumulative gain
handles graded relevance. For a small gold set, document-level recall is often enough: a hit means
a chunk from a supporting document was retrieved.

## Answer metrics

Faithfulness measures whether each claim is supported by its cited evidence. Answer relevance
measures whether the answer actually addresses the question. Context precision measures how much
of the retrieved context was useful. These metrics answer different questions, and a system can
score well on one while failing another: an answer can be faithful to a passage that does not
answer the question.

## Gold sets

A gold set is a fixed list of questions with known supporting documents and, optionally, expected
terms. It should be versioned with the code and kept small enough to run on every change. The same
questions must be used before and after a change, otherwise a difference in score may come from a
different test rather than an improvement. Gold questions should be written independently of chunk
boundaries so that chunking changes do not invalidate them.

## Reporting

A useful report shows the aggregate metrics, the per-question rows and the configuration that
produced them. Aggregate numbers without per-question detail hide regressions on a subset.
Reports should state their limitations: a small, self-authored gold set is a regression harness,
not a public benchmark, and a lexical verifier is a proxy for entailment rather than a proof.
