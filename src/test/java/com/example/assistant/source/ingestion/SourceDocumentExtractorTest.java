package com.example.assistant.source.ingestion;

import com.example.assistant.config.IngestionProperties;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.util.unit.DataSize;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SourceDocumentExtractorTest {

    @Test
    void extractsAndNormalizesPlainText() {
        SourceDocumentExtractor extractor = extractor(10_000);

        ParsedSourceDocument parsed = extractor.extract(
                "  Service   details\r\n\r\n  Submit the form.  ".getBytes(StandardCharsets.UTF_8),
                "service.txt",
                "text/plain"
        );

        assertThat(parsed.format()).isEqualTo("text");
        assertThat(parsed.content()).isEqualTo("Service details\n\nSubmit the form.");
        assertThat(parsed.pages()).containsExactly(new ExtractedPage(null, parsed.content()));
    }

    @Test
    void extractsPdfTextAndRetainsPageNumbers() throws IOException {
        ParsedSourceDocument parsed = extractor(10_000).extract(
                textPdf("First page text.", "Second page text."),
                "official.pdf",
                "application/pdf"
        );

        assertThat(parsed.format()).isEqualTo("pdf");
        assertThat(parsed.pages()).extracting(ExtractedPage::pageNumber).containsExactly(1, 2);
        assertThat(parsed.content()).contains("First page text.", "Second page text.");
    }

    @Test
    void rejectsScannedOrEmptyPdfInsteadOfCreatingEmptyContent() throws IOException {
        assertThatThrownBy(() -> extractor(10_000).extract(emptyPdf(), "scan.pdf", "application/pdf"))
                .isInstanceOfSatisfying(IngestionFailureException.class, failure -> {
                    assertThat(failure.errorCode()).isEqualTo("PDF_TEXT_UNAVAILABLE");
                    assertThat(failure.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                });
    }

    @Test
    void rejectsUnsupportedFormatMisleadingMimeAndMalformedText() {
        SourceDocumentExtractor extractor = extractor(10_000);
        assertFailure(extractor, "unsupported.doc", "application/octet-stream",
                new byte[]{1, 2, 3}, "UNSUPPORTED_FILE_TYPE");
        assertFailure(extractor, "report.txt", "image/jpeg",
                "text".getBytes(StandardCharsets.UTF_8), "FILE_TYPE_MISMATCH");
        assertFailure(extractor, "report.txt", "text/plain",
                new byte[]{(byte) 0xc3, 0x28}, "INVALID_TEXT_ENCODING");
        assertFailure(extractor, "empty.md", "text/markdown", new byte[0], "EMPTY_FILE");
    }

    @Test
    void enforcesExtractedTextLimitAndRejectsUnsafeFilenames() {
        assertFailure(extractor(4), "large.txt", "text/plain",
                "12345".getBytes(StandardCharsets.UTF_8), "DOCUMENT_TEXT_LIMIT_EXCEEDED");
        assertThatThrownBy(() -> extractor(10_000).extract(
                "text".getBytes(StandardCharsets.UTF_8),
                "..\\outside.txt",
                "text/plain"
        )).isInstanceOfSatisfying(IngestionFailureException.class, failure ->
                assertThat(failure.errorCode()).isEqualTo("INVALID_FILE_NAME"));
    }

    @Test
    void chunkingRetainsMarkdownHeadingPageAndSentenceOverlap() {
        SourceChunker chunker = new SourceChunker(properties(100, 20, 10_000));
        ParsedSourceDocument markdown = new ParsedSourceDocument(
                "markdown",
                "# Services\n\n## Eligibility\nResidents may submit a form. Supporting documents are reviewed. "
                        + "A response is sent after review.",
                List.of(new ExtractedPage(null,
                        "# Services\n\n## Eligibility\nResidents may submit a form. Supporting documents are reviewed. "
                                + "A response is sent after review."))
        );

        List<ChunkDraft> chunks = chunker.chunk(markdown);

        assertThat(chunks).isNotEmpty();
        assertThat(chunks).allSatisfy(chunk -> {
            assertThat(chunk.heading()).isEqualTo("Services > Eligibility");
            assertThat(chunk.pageNumber()).isNull();
            assertThat(chunk.content().length()).isLessThanOrEqualTo(100);
        });

        ParsedSourceDocument paged = new ParsedSourceDocument(
                "pdf",
                "Page one content. Page two content.",
                List.of(new ExtractedPage(1, "Page one content."),
                        new ExtractedPage(2, "Page two content."))
        );
        assertThat(chunker.chunk(paged)).extracting(ChunkDraft::pageNumber).containsExactly(1, 2);
    }

    @Test
    void rejectsAnUnbrokenWordThatCannotFitWithoutCorruptingIt() {
        SourceChunker chunker = new SourceChunker(properties(100, 10, 10_000));
        ParsedSourceDocument parsed = new ParsedSourceDocument(
                "text",
                "x".repeat(101),
                List.of(new ExtractedPage(null, "x".repeat(101)))
        );
        assertThatThrownBy(() -> chunker.chunk(parsed))
                .isInstanceOfSatisfying(IngestionFailureException.class, failure ->
                        assertThat(failure.errorCode()).isEqualTo("UNSPLITTABLE_TEXT"));
    }

    private static SourceDocumentExtractor extractor(int maxCharacters) {
        return new SourceDocumentExtractor(properties(1200, 150, maxCharacters), new ContentNormalizer());
    }

    private static IngestionProperties properties(int chunkSize, int overlap, int maxCharacters) {
        return new IngestionProperties(DataSize.ofMegabytes(1), maxCharacters,
                chunkSize, overlap, 20);
    }

    private static void assertFailure(
            SourceDocumentExtractor extractor,
            String filename,
            String mediaType,
            byte[] content,
            String errorCode
    ) {
        assertThatThrownBy(() -> extractor.extract(content, filename, mediaType))
                .isInstanceOfSatisfying(IngestionFailureException.class, failure ->
                        assertThat(failure.errorCode()).isEqualTo(errorCode));
    }

    private static byte[] textPdf(String... pages) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            for (String text : pages) {
                PDPage page = new PDPage();
                document.addPage(page);
                try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                    stream.beginText();
                    stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    stream.newLineAtOffset(50, 700);
                    stream.showText(text);
                    stream.endText();
                }
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private static byte[] emptyPdf() throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.addPage(new PDPage());
            document.save(output);
            return output.toByteArray();
        }
    }
}
