package dev.softwarefarm.groundtruth.verify;

import dev.softwarefarm.groundtruth.model.Models.AnswerSentence;
import dev.softwarefarm.groundtruth.model.Models.SentenceCheck;
import dev.softwarefarm.groundtruth.model.Models.VerifierReport;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CitationVerifierTest {
    private final CitationVerifier verifier = new CitationVerifier();
    private final UUID chunkId = UUID.randomUUID();
    private final Map<UUID, String> evidence = Map.of(chunkId,
            "PostgreSQL uses a GIN index to speed up full text search, and ts_rank_cd measures cover density.");

    @Test
    void supportsSentenceGroundedInCitedChunk() {
        VerifierReport report = verifier.verify(List.of(new AnswerSentence(
                "PostgreSQL uses a GIN index to speed up full text search.", List.of(chunkId))), evidence);
        assertThat(report.allSupported()).isTrue();
        assertThat(report.faithfulness()).isEqualTo(1.0);
    }

    @Test
    void flagsHallucinatedSentence() {
        VerifierReport report = verifier.verify(List.of(new AnswerSentence(
                "The moon is made of cheese and orbits Jupiter.", List.of(chunkId))), evidence);
        SentenceCheck check = report.sentences().get(0);
        assertThat(check.supported()).isFalse();
        assertThat(check.note()).contains("weak support");
        assertThat(report.unsupportedCount()).isEqualTo(1);
    }

    @Test
    void flagsSentenceWithNoCitation() {
        VerifierReport report = verifier.verify(List.of(new AnswerSentence(
                "PostgreSQL uses a GIN index.", List.of())), evidence);
        assertThat(report.sentences().get(0).supported()).isFalse();
        assertThat(report.sentences().get(0).note()).isEqualTo("no citation");
    }

    @Test
    void flagsNumberMissingFromEvidence() {
        VerifierReport report = verifier.verify(List.of(new AnswerSentence(
                "PostgreSQL uses 42 GIN indexes for search.", List.of(chunkId))), evidence);
        SentenceCheck check = report.sentences().get(0);
        assertThat(check.supported()).isFalse();
        assertThat(check.note()).contains("number not present");
    }

    @Test
    void flagsCitationToChunkOutsideEvidence() {
        VerifierReport report = verifier.verify(List.of(new AnswerSentence(
                "PostgreSQL uses a GIN index.", List.of(UUID.randomUUID()))), evidence);
        assertThat(report.sentences().get(0).note()).contains("not in the retrieved evidence");
    }

    @Test
    void emptyAnswerIsNotReportedAsFaithful() {
        VerifierReport report = verifier.verify(List.of(), evidence);
        assertThat(report.allSupported()).isFalse();
        assertThat(report.faithfulness()).isZero();
    }
}
