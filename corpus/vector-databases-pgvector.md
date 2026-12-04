# Vector Search with pgvector

pgvector is a PostgreSQL extension that adds a vector column type, distance operators and
approximate nearest neighbour indexes. It lets a relational database store embeddings beside
normal application data, so a small team can run retrieval without a separate vector database.

## Distance operators

pgvector defines three distance operators. The operator <-> computes Euclidean (L2) distance. The
operator <#> computes negative inner product. The operator <=> computes cosine distance, which is
one minus cosine similarity. Cosine distance is the usual choice for text embeddings because it
ignores vector magnitude and compares direction.

## Indexes

Without an index, a query compares the question vector with every stored vector and is exact but
slow. The HNSW index builds a multi-layer graph for approximate nearest neighbour search and gives
good recall with low latency; its main build parameters are m, the number of neighbours per node,
and ef_construction, the size of the candidate list during construction. IVFFlat is an alternative
that partitions vectors into lists and probes a subset at query time. Both indexes trade a small
amount of recall for a large speed gain.

## Storing embeddings

An embedding column must declare its dimension, for example vector(384). The dimension must match
the embedding model, because a vector of the wrong length cannot be compared or indexed. Changing
the model therefore requires a migration and a full re-embedding of the corpus.

## Operational notes

The HNSW index should be created after the initial data load when the corpus is large, because
building it on an empty table and inserting afterwards is slower. Index build memory is controlled
by maintenance_work_mem. A cosine index uses the vector_cosine_ops operator class. Because the
vectors live in PostgreSQL, a single transaction can update a document row and its chunks together,
which keeps re-ingestion consistent.
