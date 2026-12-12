package com.example.assistant.source.ingestion;

import com.example.assistant.config.IngestionProperties;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class SourceDocumentExtractor {

    private static final String OCTET_STREAM = "application/octet-stream";

    private final IngestionProperties properties;
    private final ContentNormalizer normalizer;

    public SourceDocumentExtractor(IngestionProperties properties, ContentNormalizer normalizer) {
        this.properties = properties;
        this.normalizer = normalizer;
    }

    public ParsedSourceDocument extract(byte[] bytes, String originalFileName, String contentType) {
        if (bytes == null || bytes.length == 0) {
            throw failure("EMPTY_FILE", "The uploaded file is empty", HttpStatus.BAD_REQUEST);
        }
        String fileName = validateFileName(originalFileName);
        String extension = extension(fileName);
        if (!List.of("txt", "md", "markdown", "pdf").contains(extension)) {
            throw failure(
                    "UNSUPPORTED_FILE_TYPE",
                    "Only plain text, Markdown, and text-based PDF files are supported",
                    HttpStatus.BAD_REQUEST
            );
        }
        String mediaType = normalizeMediaType(contentType);
        validateMediaType(extension, mediaType, bytes);

        return switch (extension) {
            case "txt" -> parseText(bytes, "text");
            case "md", "markdown" -> parseText(bytes, "markdown");
            case "pdf" -> parsePdf(bytes);
            default -> throw failure(
                    "UNSUPPORTED_FILE_TYPE",
                    "Only plain text, Markdown, and text-based PDF files are supported",
                    HttpStatus.BAD_REQUEST
            );
        };
    }

    private ParsedSourceDocument parseText(byte[] bytes, String format) {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException exception) {
            throw failure("INVALID_TEXT_ENCODING", "Text files must use valid UTF-8 encoding",
                    HttpStatus.BAD_REQUEST);
        }
        if (text.indexOf('\0') >= 0) {
            throw failure("INVALID_TEXT_CONTENT", "The uploaded text file contains invalid characters",
                    HttpStatus.BAD_REQUEST);
        }
        String normalized = normalizer.normalize(text);
        validateExtractedContent(normalized);
        return new ParsedSourceDocument(format, normalized, List.of(new ExtractedPage(null, normalized)));
    }

    private ParsedSourceDocument parsePdf(byte[] bytes) {
        List<ExtractedPage> pages = new ArrayList<>();
        StringBuilder fullContent = new StringBuilder();
        try (PDDocument document = Loader.loadPDF(bytes)) {
            if (document.isEncrypted()) {
                throw failure("ENCRYPTED_PDF", "Password-protected PDF files are not supported",
                        HttpStatus.BAD_REQUEST);
            }
            if (document.getNumberOfPages() > properties.maxPdfPages()) {
                throw failure("PDF_PAGE_LIMIT_EXCEEDED", "The PDF has too many pages for ingestion",
                        HttpStatus.PAYLOAD_TOO_LARGE);
            }
            PDFTextStripper stripper = new PDFTextStripper();
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String pageText = normalizer.normalize(stripper.getText(document));
                if (pageText.isBlank()) {
                    continue;
                }
                if (!fullContent.isEmpty()) {
                    fullContent.append("\n\n");
                }
                fullContent.append(pageText);
                if (fullContent.length() > properties.maxDocumentCharacters()) {
                    throw failure("DOCUMENT_TEXT_LIMIT_EXCEEDED",
                            "Extracted text exceeds the configured document limit",
                            HttpStatus.PAYLOAD_TOO_LARGE);
                }
                pages.add(new ExtractedPage(page, pageText));
            }
        } catch (IngestionFailureException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            throw failure("UNREADABLE_PDF", "The PDF could not be read safely",
                    HttpStatus.BAD_REQUEST);
        }
        if (pages.isEmpty()) {
            throw failure("PDF_TEXT_UNAVAILABLE",
                    "No extractable text was found; scanned PDFs are unsupported because OCR is not enabled",
                    HttpStatus.UNPROCESSABLE_ENTITY);
        }
        String content = fullContent.toString();
        validateExtractedContent(content);
        return new ParsedSourceDocument("pdf", content, List.copyOf(pages));
    }

    private void validateExtractedContent(String content) {
        if (content.isBlank()) {
            throw failure("EMPTY_EXTRACTED_CONTENT", "The file contains no usable text",
                    HttpStatus.UNPROCESSABLE_ENTITY);
        }
        if (content.length() > properties.maxDocumentCharacters()) {
            throw failure("DOCUMENT_TEXT_LIMIT_EXCEEDED",
                    "Extracted text exceeds the configured document limit",
                    HttpStatus.PAYLOAD_TOO_LARGE);
        }
    }

    private static void validateMediaType(String extension, String mediaType, byte[] bytes) {
        boolean accepted = switch (extension) {
            case "txt" -> mediaType.equals("text/plain") || mediaType.equals(OCTET_STREAM);
            case "md", "markdown" -> mediaType.equals("text/markdown")
                    || mediaType.equals("text/x-markdown")
                    || mediaType.equals("text/plain")
                    || mediaType.equals(OCTET_STREAM);
            case "pdf" -> (mediaType.equals("application/pdf") || mediaType.equals(OCTET_STREAM))
                    && hasPdfHeader(bytes);
            default -> false;
        };
        if (!accepted) {
            throw failure("FILE_TYPE_MISMATCH",
                    "File extension, media type, and file content do not match a supported format",
                    HttpStatus.BAD_REQUEST);
        }
        if (!extension.equals("pdf") && hasPdfHeader(bytes)) {
            throw failure("FILE_TYPE_MISMATCH",
                    "File extension, media type, and file content do not match a supported format",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private static boolean hasPdfHeader(byte[] bytes) {
        int length = Math.min(bytes.length, 1024);
        byte[] signature = "%PDF-".getBytes(StandardCharsets.US_ASCII);
        outer:
        for (int offset = 0; offset <= length - signature.length; offset++) {
            for (int index = 0; index < signature.length; index++) {
                if (bytes[offset + index] != signature[index]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    public static String validateFileName(String fileName) {
        if (fileName == null || fileName.isBlank() || fileName.length() > 255
                || fileName.contains("/") || fileName.contains("\\") || fileName.contains("..")
                || fileName.chars().anyMatch(Character::isISOControl)) {
            throw failure("INVALID_FILE_NAME", "The uploaded filename is invalid",
                    HttpStatus.BAD_REQUEST);
        }
        return fileName.trim();
    }

    public static String normalizeMediaType(String mediaType) {
        if (mediaType == null || mediaType.isBlank()) {
            return OCTET_STREAM;
        }
        String normalized = mediaType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.length() > 128
                || !normalized.matches("[a-z0-9!#$&^_.+-]+/[a-z0-9!#$&^_.+-]+")) {
            throw failure("INVALID_MEDIA_TYPE", "The uploaded file media type is invalid",
                    HttpStatus.BAD_REQUEST);
        }
        return normalized;
    }

    private static String extension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static IngestionFailureException failure(String code, String message, HttpStatus status) {
        return new IngestionFailureException(code, message, status);
    }
}
