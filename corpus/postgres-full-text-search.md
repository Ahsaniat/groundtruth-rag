# PostgreSQL Full-Text Search

PostgreSQL includes a full-text search engine that needs no extra service. It normalises text into
lexemes, removes stopwords, applies stemming and ranks matches. For a small RAG system it is a
strong lexical retriever and a useful complement to vector search.

## tsvector and tsquery

A tsvector is a sorted list of lexemes with their positions in the document. A tsquery is a boolean
expression of lexemes, for example 'retrieval & evaluation'. The match operator @@ returns true
when a tsvector satisfies a tsquery. Because both sides are normalised, a search for "indexes" can
match a document that says "index".

## Indexes

A GIN index on the tsvector column makes full-text search fast on large tables. The index stores
lexemes and their positions, so it can answer containment queries without scanning every row. A
GiST index is also possible but is usually larger and slower for this workload. The tsvector can be
a generated column, which keeps it in sync with the text automatically.

## Ranking

The function ts_rank_cd ranks documents by cover density: it rewards matches whose lexemes are
close together, which approximates phrase proximity. The function ts_rank uses a simpler frequency
model. Neither is exactly BM25, but both provide a usable lexical ranking. Scores are not
comparable across queries, so they should be fused by rank rather than added to similarity scores.

## Query parsing

The function websearch_to_tsquery parses user input in the style of a web search box. It treats
quoted text as a phrase, supports OR and a leading minus for exclusion, and does not throw on
stray punctuation. That makes it safer for an API than to_tsquery, which requires strict syntax.
A query made only of stopwords produces an empty tsquery, so the caller should still run dense
retrieval and merge whatever it finds.
