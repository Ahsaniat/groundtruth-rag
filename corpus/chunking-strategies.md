# Chunking Strategies for Retrieval

Chunking decides what unit of text is embedded, retrieved and cited. It is one of the highest
leverage choices in a RAG system, because a retriever can only return what a chunk contains.

## Size trade-offs

Small chunks are precise but lose context: a pronoun may point to a sentence in another chunk.
Large chunks keep context but dilute the embedding, because one vector must represent several
ideas, and they waste context window space when several are retrieved. A common starting point is
180 words with 40 words of overlap. The right size depends on the documents and the questions, so
it should be measured rather than assumed.

## Overlap

Overlap repeats the end of one chunk at the start of the next. It protects against a fact being cut
at a boundary, at the cost of storing some text twice and occasionally returning near-duplicate
results. Sentence-aligned overlap is better than a raw word cut because it keeps the repeated text
readable and citable.

## Heading awareness

Heading-aware chunking records the section heading with each chunk. The heading is useful in three
places: it can be prepended to the text before embedding, it can be matched directly by the
reranker, and it can be shown in a citation so a reader knows where the passage came from. A
document with clear headings produces better chunks than one long undifferentiated page.

## Stability

Chunk identifiers should be deterministic, derived from the document and the chunk ordinal, so
that citations remain comparable across re-ingestion. Ingesting the same unchanged document twice
should write nothing; a content hash is a simple way to detect that case. When a document changes,
delete its old chunks and insert the new set in one transaction so readers never see a half-updated
document.

## What to measure

Compare chunk sizes on the same gold questions. Track retrieval recall at k and inspect the chunks
that were missed. If a supporting fact is split across chunks, reduce the size or increase the
overlap. If retrieved chunks contain too many unrelated ideas, reduce the size. Chunking is a
tuning parameter, not a one-time decision.
