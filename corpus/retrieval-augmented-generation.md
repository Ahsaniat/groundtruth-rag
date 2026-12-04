# Retrieval-Augmented Generation

Retrieval-augmented generation (RAG) combines a retrieval component with a generative language
model. Instead of relying only on parameters learned during training, the system fetches relevant
passages from an external corpus and places them in the model's context before it answers. RAG is
therefore an architecture, not a model: the quality of the answer depends on the corpus, the
chunking, the retriever, the reranker and the generator.

## The pipeline

A typical pipeline has eight stages. Ingestion reads source documents and normalises their text.
Chunking splits each document into passages small enough to embed and cite. Embedding maps every
chunk to a vector. Indexing stores those vectors and a lexical index in a database. Retrieval finds
candidate chunks for a question. Reranking orders the candidates with a second, more precise
scorer. Generation writes an answer from the selected evidence. Verification checks each answer
sentence against the evidence it cites.

## RAG versus fine-tuning

RAG retrieves evidence at inference time and does not change the model's weights. Fine-tuning
updates weights on example data, which can teach style or format but does not give the model a
reliable way to quote a source. The two techniques are complementary: a fine-tuned model can still
use retrieval, and a RAG system can use a model that was fine-tuned for instruction following.
Because RAG keeps the evidence outside the model, a corpus change takes effect after re-ingestion
rather than after a training run.

## Grounding and its limits

Grounding means tying generated claims to retrieved evidence. A grounded system should cite the
chunk that supports each sentence and should refuse to answer when the evidence is missing.
Grounding reduces hallucination but does not eliminate it: a model can still misread a passage,
combine two passages incorrectly, or cite a chunk that does not contain the claim. That is why a
citation verifier is a separate component rather than a prompt instruction.

## Common failure modes

Retrieval failure happens when the supporting passage is not in the candidate set; no generator can
recover from it. Context dilution happens when too many weak chunks crowd out the useful one.
Chunking failure splits a fact across a boundary so that neither half is sufficient. Citation drift
happens when the answer is correct but cites the wrong chunk. Evaluation should measure retrieval
and generation separately, because a single end-to-end score hides which stage failed.
