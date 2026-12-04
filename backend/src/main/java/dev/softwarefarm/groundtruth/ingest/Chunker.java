package dev.softwarefarm.groundtruth.ingest;

import dev.softwarefarm.groundtruth.util.Text;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Heading-aware paragraph chunker. Target ~180 words with a ~40 word sentence overlap,
 * so a fact split across a boundary is still retrievable from one chunk.
 */
@Component
public class Chunker {
    public static final int DEFAULT_TARGET_WORDS = 180;
    public static final int DEFAULT_OVERLAP_WORDS = 40;

    public record Draft(int ordinal, String heading, String content, int wordCount) {}

    private record Block(String heading, String text) {}

    private final int targetWords;
    private final int overlapWords;

    public Chunker() {
        this(DEFAULT_TARGET_WORDS, DEFAULT_OVERLAP_WORDS);
    }

    public Chunker(int targetWords, int overlapWords) {
        this.targetWords = targetWords;
        this.overlapWords = overlapWords;
    }

    public List<Draft> chunk(String markdown) {
        List<Block> blocks = blocks(markdown);
        List<Draft> drafts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int currentWords = 0;
        String currentHeading = null;
        String overlap = "";

        for (Block block : blocks) {
            for (String piece : splitLarge(block.text())) {
                int words = Text.wordCount(piece);
                if (currentWords > 0 && currentWords + words > targetWords) {
                    add(drafts, currentHeading, current.toString());
                    overlap = tail(current.toString());
                    current.setLength(0);
                    currentWords = 0;
                    currentHeading = null;
                }
                if (currentHeading == null) currentHeading = block.heading();
                if (currentWords == 0 && !overlap.isBlank()) {
                    current.append(overlap).append("\n\n");
                    currentWords += Text.wordCount(overlap);
                }
                current.append(piece.strip()).append("\n\n");
                currentWords += words;
            }
        }
        if (!current.isEmpty()) add(drafts, currentHeading, current.toString());

        // A tiny trailing chunk is noise; fold it into the previous one.
        if (drafts.size() > 1 && drafts.get(drafts.size() - 1).wordCount() < 40) {
            Draft last = drafts.remove(drafts.size() - 1);
            Draft prev = drafts.remove(drafts.size() - 1);
            String merged = prev.content().strip() + "\n\n" + last.content().strip();
            drafts.add(new Draft(prev.ordinal(), prev.heading(), merged, Text.wordCount(merged)));
        }
        // Renumber after any merge so ordinals stay contiguous and deterministic.
        List<Draft> numbered = new ArrayList<>(drafts.size());
        for (int i = 0; i < drafts.size(); i++) {
            Draft d = drafts.get(i);
            numbered.add(new Draft(i, d.heading(), d.content().strip(), Text.wordCount(d.content())));
        }
        return numbered;
    }

    private void add(List<Draft> drafts, String heading, String content) {
        String clean = content.strip();
        if (clean.isEmpty()) return;
        drafts.add(new Draft(drafts.size(), heading, clean, Text.wordCount(clean)));
    }

    private List<Block> blocks(String markdown) {
        String cleaned = markdown.replace("\r\n", "\n");
        String[] paragraphs = cleaned.split("\n\\s*\n");
        String heading = null;
        List<Block> out = new ArrayList<>();
        for (String paragraph : paragraphs) {
            String p = paragraph.strip();
            if (p.isEmpty()) continue;
            if (p.startsWith("#")) {
                heading = p.replaceFirst("^#+\\s*", "").strip();
                continue;
            }
            if (p.startsWith("License:") || p.startsWith("Source:")) continue;
            if (p.startsWith("---")) continue;
            out.add(new Block(heading, p));
        }
        return out;
    }

    private List<String> splitLarge(String text) {
        if (Text.wordCount(text) <= targetWords * 1.5) return List.of(text);
        List<String> sentences = Text.sentences(text);
        if (sentences.size() <= 1) return List.of(text);
        List<String> parts = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        int words = 0;
        for (String sentence : sentences) {
            int w = Text.wordCount(sentence);
            if (words > 0 && words + w > targetWords) {
                parts.add(sb.toString().strip());
                sb.setLength(0);
                words = 0;
            }
            sb.append(sentence).append(' ');
            words += w;
        }
        if (!sb.isEmpty()) parts.add(sb.toString().strip());
        return parts;
    }

    private String tail(String content) {
        List<String> sentences = Text.sentences(content);
        StringBuilder sb = new StringBuilder();
        for (int i = sentences.size() - 1; i >= 0; i--) {
            String s = sentences.get(i);
            int candidate = Text.wordCount(sb.toString()) + Text.wordCount(s);
            if (candidate > overlapWords && !sb.isEmpty()) break;
            sb.insert(0, s + " ");
            if (candidate >= overlapWords) break;
        }
        return sb.toString().strip();
    }
}
