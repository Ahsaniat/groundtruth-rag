package dev.softwarefarm.groundtruth.answer;

import dev.softwarefarm.groundtruth.model.Models.RetrievedChunk;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ExtractiveAnswererTest {
    private final ExtractiveAnswerer answerer = new ExtractiveAnswerer();

    private static RetrievedChunk chunk(String text, int ordinal) {
        UUID id = UUID.nameUUIDFromBytes(("chunk" + ordinal).getBytes());
        return new RetrievedChunk(id, UUID.randomUUID(), "postgres", "Postgres", ordinal,
                "Indexes", text, 0.8, 0.5, 1, 1, 0.03, 0.5);
    }

    @Test
    void selectsSentenceThatMatchesTheQuestion() {
        List<RetrievedChunk> chunks = List.of(
                chunk("A GIN index speeds up full text search in PostgreSQL. It stores lexemes.", 0),
                chunk("Docker Compose starts containers. A volume stores database files.", 1));
        AnswerDraft draft = answerer.answer("Which index speeds up full text search?", chunks, 2);
        assertThat(draft.answer()).contains("GIN");
        assertThat(draft.sentences()).isNotEmpty();
        assertThat(draft.sentences().get(0).citationIds()).isNotEmpty();
    }

    @Test
    void respectsSentenceLimit() {
        List<RetrievedChunk> chunks = List.of(
                chunk("Alpha beta gamma delta epsilon zeta. One two three four five six.", 0),
                chunk("Seven eight nine ten eleven twelve. Red green blue yellow orange purple.", 1));
        AnswerDraft draft = answerer.answer("alpha red", chunks, 1);
        assertThat(draft.sentences()).hasSize(1);
    }

    @Test
    void handlesEmptyEvidence() {
        AnswerDraft draft = answerer.answer("anything", List.of(), 3);
        assertThat(draft.answer()).contains("No supporting passages");
        assertThat(draft.sentences()).isEmpty();
    }
}
