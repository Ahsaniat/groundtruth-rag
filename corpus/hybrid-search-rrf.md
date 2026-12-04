# Hybrid Search and Reciprocal Rank Fusion

Hybrid search combines lexical retrieval with dense vector retrieval. Lexical retrieval matches
exact terms and rare words well; dense retrieval matches paraphrases and meaning. Neither is best
for every question, so a practical system runs both and merges the result lists.

## Why raw scores cannot be added

A lexical score such as ts_rank_cd and a cosine similarity live on different scales. Adding them
directly lets whichever scorer has the larger range dominate, and the balance changes with the
query. Normalising each list helps but is sensitive to outliers. Reciprocal rank fusion avoids the
problem by using only the position of each result.

## The RRF formula

Reciprocal rank fusion assigns each document a score equal to the sum, over every result list, of
one divided by k plus the document's rank in that list. The constant k, commonly 60, softens the
advantage of the very top ranks. A document that appears in both lists receives two contributions
and therefore rises above a document that appears in only one. The formula needs no training and
no score calibration, which makes it easy to explain and hard to overfit.

## Reranking

Fusion produces a candidate list, not a final order. A reranker applies a second scorer to the top
candidates, for example query-term coverage, heading match or a cross-encoder. Because the
reranker sees only a few dozen candidates, it can be more expensive than the first-stage retriever.
Keeping the rerank transparent, with named features and weights, makes ranking decisions
reviewable. The final top-k is what the answerer sees, so reranking quality directly limits answer
quality.

## Evaluation

Hybrid search should be evaluated against each single retriever on the same gold questions.
Recall at k shows whether fusion finds the evidence at all, and mean reciprocal rank shows whether
it puts the evidence near the top. If fusion does not beat the better single retriever, the extra
complexity is not justified.
