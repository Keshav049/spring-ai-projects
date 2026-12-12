package com.example.assistant.source.ingestion;

import com.example.assistant.config.IngestionProperties;
import com.example.assistant.exception.DuplicateResourceException;
import com.example.assistant.source.api.CreateSourceVersionRequest;
import com.example.assistant.source.domain.SourceNotFoundException;
import com.example.assistant.source.persistence.SourceDocumentJpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class SourceIngestionService {

    private final IngestionProperties properties;
    private final SourceDocumentJpaRepository sourceRepository;
    private final SourceDocumentExtractor extractor;
    private final SourceChunker chunker;
    private final SourceVersionPersistenceService persistenceService;
    private final IngestionFailureRecorder failureRecorder;

    public SourceIngestionService(
            IngestionProperties properties,
            SourceDocumentJpaRepository sourceRepository,
            SourceDocumentExtractor extractor,
            SourceChunker chunker,
            SourceVersionPersistenceService persistenceService,
            IngestionFailureRecorder failureRecorder
    ) {
        this.properties = properties;
        this.sourceRepository = sourceRepository;
        this.extractor = extractor;
        this.chunker = chunker;
        this.persistenceService = persistenceService;
        this.failureRecorder = failureRecorder;
    }

    public SourceIngestionResponse ingest(
            UUID sourceId,
            MultipartFile file,
            LocalDate publicationDate,
            String actorSubject
    ) {
        if (file == null) {
            throw failure("EMPTY_FILE", "A source file is required", HttpStatus.BAD_REQUEST);
        }
        sourceRepository.findById(sourceId).orElseThrow(SourceNotFoundException::new);
        String fileName = safeFileName(file.getOriginalFilename());
        String mediaType;
        try {
            mediaType = SourceDocumentExtractor.normalizeMediaType(file.getContentType());
        } catch (IngestionFailureException failure) {
            failureRecorder.record(
                    sourceId, null, fileName, "application/octet-stream", failure.errorCode()
            );
            throw failure;
        }
        if (file.getSize() > properties.maxFileSize().toBytes()) {
            IngestionFailureException failure = failure(
                    "FILE_TOO_LARGE",
                    "The uploaded file exceeds the configured size limit",
                    HttpStatus.PAYLOAD_TOO_LARGE
            );
            failureRecorder.record(sourceId, null, fileName, mediaType, failure.errorCode());
            throw failure;
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            IngestionFailureException failure = failure(
                    "UNREADABLE_UPLOAD",
                    "The uploaded file could not be read",
                    HttpStatus.BAD_REQUEST
            );
            failureRecorder.record(sourceId, null, fileName, mediaType, failure.errorCode());
            throw failure;
        }
        return ingestBytes(sourceId, bytes, fileName, mediaType, publicationDate, actorSubject);
    }

    public SourceIngestionResponse ingestText(
            UUID sourceId,
            CreateSourceVersionRequest request,
            String actorSubject
    ) {
        sourceRepository.findById(sourceId).orElseThrow(SourceNotFoundException::new);
        byte[] bytes = request.content().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > properties.maxFileSize().toBytes()) {
            IngestionFailureException failure = failure(
                    "FILE_TOO_LARGE",
                    "The source text exceeds the configured size limit",
                    HttpStatus.PAYLOAD_TOO_LARGE
            );
            failureRecorder.record(
                    sourceId, checksum(bytes), "source-version.txt", "text/plain", failure.errorCode()
            );
            throw failure;
        }
        return ingestBytes(sourceId, bytes, "source-version.txt", "text/plain",
                request.publicationDate(), actorSubject);
    }

    private SourceIngestionResponse ingestBytes(
            UUID sourceId,
            byte[] bytes,
            String fileName,
            String mediaType,
            LocalDate publicationDate,
            String actorSubject
    ) {
        sourceRepository.findById(sourceId).orElseThrow(SourceNotFoundException::new);
        if (bytes.length > properties.maxFileSize().toBytes()) {
            IngestionFailureException failure = failure(
                    "FILE_TOO_LARGE",
                    "The uploaded file exceeds the configured size limit",
                    HttpStatus.PAYLOAD_TOO_LARGE
            );
            failureRecorder.record(
                    sourceId, null, fileName, mediaType, failure.errorCode()
            );
            throw failure;
        }
        String inputChecksum = checksum(bytes);
        try {
            ParsedSourceDocument parsed = extractor.extract(bytes, fileName, mediaType);
            return persistenceService.persist(
                    sourceId,
                    parsed,
                    chunker.chunk(parsed),
                    publicationDate,
                    inputChecksum,
                    fileName,
                    mediaType,
                    actorSubject
            );
        } catch (IngestionFailureException exception) {
            failureRecorder.record(sourceId, inputChecksum, fileName, mediaType, exception.errorCode());
            throw exception;
        } catch (DuplicateResourceException exception) {
            failureRecorder.record(sourceId, inputChecksum, fileName, mediaType, "DUPLICATE_CONTENT");
            throw exception;
        } catch (RuntimeException exception) {
            failureRecorder.record(sourceId, inputChecksum, fileName, mediaType, "INGESTION_FAILED");
            throw exception;
        }
    }

    private static String safeFileName(String fileName) {
        try {
            return SourceDocumentExtractor.validateFileName(fileName);
        } catch (IngestionFailureException exception) {
            return "invalid-upload";
        }
    }

    private static String checksum(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", exception);
        }
    }

    private static IngestionFailureException failure(String code, String message, HttpStatus status) {
        return new IngestionFailureException(code, message, status);
    }
}
