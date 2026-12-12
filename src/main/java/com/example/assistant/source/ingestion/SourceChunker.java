package com.example.assistant.source.ingestion;

import com.example.assistant.config.IngestionProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class SourceChunker {

    private static final Pattern MARKDOWN_HEADING = Pattern.compile("^(#{1,6})\\s+(.+?)\\s*#*\\s*$");
    private static final Pattern SENTENCE_BOUNDARY = Pattern.compile("(?<=[.!?।॥])\\s+|\\n{2,}");

    private final IngestionProperties properties;

    public SourceChunker(IngestionProperties properties) {
        this.properties = properties;
    }

    public List<ChunkDraft> chunk(ParsedSourceDocument document) {
        List<ChunkDraft> chunks = new ArrayList<>();
        for (ExtractedPage page : document.pages()) {
            chunkPage(page, document.format().equals("markdown"), chunks);
        }
        if (chunks.isEmpty()) {
            throw new IngestionFailureException(
                    "EMPTY_EXTRACTED_CONTENT",
                    "The file contains no usable text",
                    org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY
            );
        }
        return List.copyOf(chunks);
    }

    private void chunkPage(ExtractedPage page, boolean markdown, List<ChunkDraft> chunks) {
        List<String> headingPath = new ArrayList<>();
        StringBuilder section = new StringBuilder();
        String heading = null;
        for (String line : page.text().split("\n", -1)) {
            Matcher headingMatcher = MARKDOWN_HEADING.matcher(line);
            if (markdown && headingMatcher.matches()) {
                emitSection(section.toString(), heading, page.pageNumber(), chunks);
                section.setLength(0);
                int level = headingMatcher.group(1).length();
                while (headingPath.size() >= level) {
                    headingPath.remove(headingPath.size() - 1);
                }
                headingPath.add(headingMatcher.group(2).strip());
                heading = String.join(" > ", headingPath);
                if (heading.length() > 1000) {
                    throw new IngestionFailureException(
                            "HEADING_TOO_LARGE",
                            "A document heading exceeds the supported size",
                            org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY
                    );
                }
            } else if (line.isBlank()) {
                if (!section.isEmpty() && !section.toString().endsWith("\n\n")) {
                    section.append("\n\n");
                }
            } else {
                if (!section.isEmpty() && !section.toString().endsWith("\n\n")) {
                    section.append(' ');
                }
                section.append(line.strip());
            }
        }
        emitSection(section.toString(), heading, page.pageNumber(), chunks);
    }

    private void emitSection(String text, String heading, Integer pageNumber, List<ChunkDraft> chunks) {
        String normalized = text.strip();
        if (normalized.isEmpty()) {
            return;
        }
        List<String> units = splitSentences(normalized);
        StringBuilder current = new StringBuilder();
        for (String unit : units) {
            if (unit.length() > properties.chunkSize()) {
                flush(current, heading, pageNumber, chunks);
                appendLongUnit(unit, heading, pageNumber, chunks);
                continue;
            }
            int addition = unit.length() + (current.isEmpty() ? 0 : 1);
            if (current.length() + addition > properties.chunkSize()) {
                String previous = current.toString();
                flush(current, heading, pageNumber, chunks);
                String overlap = overlapSuffix(previous);
                if (overlap.length() + unit.length() + 1 <= properties.chunkSize()) {
                    current.append(overlap);
                    if (!current.isEmpty()) {
                        current.append(' ');
                    }
                }
            }
            if (!current.isEmpty()) {
                current.append(' ');
            }
            current.append(unit);
        }
        flush(current, heading, pageNumber, chunks);
    }

    private void appendLongUnit(
            String unit,
            String heading,
            Integer pageNumber,
            List<ChunkDraft> chunks
    ) {
        StringBuilder part = new StringBuilder();
        for (String word : unit.split("\\s+")) {
            if (word.length() > properties.chunkSize()) {
                throw new IngestionFailureException(
                        "UNSPLITTABLE_TEXT",
                        "A text segment exceeds the configured chunk size without safe word boundaries",
                        org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY
                );
            }
            if (!part.isEmpty() && part.length() + 1 + word.length() > properties.chunkSize()) {
                String previous = part.toString();
                flush(part, heading, pageNumber, chunks);
                String overlap = overlapSuffix(previous);
                if (overlap.length() + 1 + word.length() <= properties.chunkSize()) {
                    part.append(overlap).append(' ');
                }
            }
            if (!part.isEmpty()) {
                part.append(' ');
            }
            part.append(word);
        }
        flush(part, heading, pageNumber, chunks);
    }

    private List<String> splitSentences(String text) {
        List<String> units = new ArrayList<>();
        for (String paragraph : text.split("\\n{2,}")) {
            for (String sentence : SENTENCE_BOUNDARY.split(paragraph)) {
                String value = sentence.strip();
                if (!value.isEmpty()) {
                    units.add(value);
                }
            }
        }
        return units;
    }

    private String overlapSuffix(String previous) {
        int target = Math.max(0, previous.length() - properties.chunkOverlap());
        int boundary = previous.indexOf(' ', target);
        if (boundary < 0 || boundary + 1 >= previous.length()) {
            return "";
        }
        return previous.substring(boundary + 1);
    }

    private static void flush(
            StringBuilder buffer,
            String heading,
            Integer pageNumber,
            List<ChunkDraft> chunks
    ) {
        String value = buffer.toString().strip();
        if (!value.isEmpty()) {
            chunks.add(new ChunkDraft(heading, pageNumber, value));
        }
        buffer.setLength(0);
    }
}
