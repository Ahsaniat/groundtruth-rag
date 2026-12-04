# Citation Grounding and Verification

Citation grounding attaches an evidence identifier to every factual claim in an answer. A citation
is not decoration: it is a testable link between a sentence and the passage that is supposed to
support it. If the link is missing or wrong, a reader cannot check the answer, and an automated
system cannot tell a grounded answer from a confident guess.

## What a verifier checks

A citation verifier checks each answer sentence against the chunk or chunks it cites. It first
confirms that every cited chunk exists in the retrieved evidence. It then measures how much of the
sentence is supported by that evidence. Sentences with no citation are flagged. Sentences whose
support falls below a threshold are flagged as weakly supported. A number in the sentence that does
not appear in the cited chunk is a strong signal of an unsupported claim and is flagged even when
the surrounding words match.

## Faithfulness

Faithfulness is the share of answer sentences that are supported by their cited evidence. It is a
sentence-level metric, so one bad sentence lowers the score even if the rest of the answer is
correct. Faithfulness does not measure whether the answer is useful or complete; a short answer can
be faithful and still miss the point. It answers a narrower question: did the system claim only
what its evidence supports?

## Designing for review

Unsupported claims should be shown to the reader, not silently removed. Showing them makes the
failure visible and gives a reviewer a chance to judge severity. A good interface marks each
sentence as supported, weakly supported or uncited, and links it to the chunk that was checked.
The verifier should be deterministic and cheap enough to run on every answer, with a stronger
model reserved for offline audits. Verification is a guardrail, not a substitute for evaluation on
a fixed gold set.
