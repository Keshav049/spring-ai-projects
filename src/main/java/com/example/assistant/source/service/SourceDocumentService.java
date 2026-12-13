package com.example.assistant.source.service;

import com.example.assistant.source.api.ChangeSourceStatusRequest;
import com.example.assistant.source.api.CreateSourceRequest;
import com.example.assistant.source.api.CreateSourceVersionRequest;
import com.example.assistant.source.api.PageResponse;
import com.example.assistant.source.api.SourceResponse;
import com.example.assistant.source.api.SourceVersionResponse;
import com.example.assistant.source.domain.Jurisdiction;
import com.example.assistant.source.domain.InvalidSourceTransitionException;
import com.example.assistant.source.domain.SourceAuditEventType;
import com.example.assistant.source.domain.SourceNotFoundException;
import com.example.assistant.source.domain.SourceStatus;
import com.example.assistant.source.domain.SourceVersionNotFoundException;
import com.example.assistant.source.domain.SourceVersionStatus;
import com.example.assistant.source.persistence.SourceAuditEventEntity;
import com.example.assistant.source.persistence.SourceAuditEventJpaRepository;
import com.example.assistant.source.persistence.SourceDocumentEntity;
import com.example.assistant.source.persistence.SourceDocumentJpaRepository;
import com.example.assistant.source.persistence.SourceVersionEntity;
import com.example.assistant.source.persistence.SourceVersionJpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SourceDocumentService {

    private static final List<SourceVersionStatus> PUBLIC_HISTORY_STATUSES =
            List.of(SourceVersionStatus.PUBLISHED, SourceVersionStatus.SUPERSEDED);

    private final SourceDocumentJpaRepository sourceRepository;
    private final SourceVersionJpaRepository versionRepository;
    private final SourceAuditEventJpaRepository auditRepository;

    public SourceDocumentService(
            SourceDocumentJpaRepository sourceRepository,
            SourceVersionJpaRepository versionRepository,
            SourceAuditEventJpaRepository auditRepository
    ) {
        this.sourceRepository = sourceRepository;
        this.versionRepository = versionRepository;
        this.auditRepository = auditRepository;
    }

    @Transactional
    public SourceResponse create(CreateSourceRequest request, String actorSubject) {
        validateActor(actorSubject);
        SourceDocumentEntity source = new SourceDocumentEntity(
                UUID.randomUUID(),
                request.title().trim(),
                trimToNull(request.description()),
                request.issuingOrganization().trim(),
                validateAndNormalizeUrl(request.officialUrl()),
                Jurisdiction.fromCode(request.jurisdiction()).code(),
                request.category().trim(),
                request.publicationDate()
        );
        sourceRepository.saveAndFlush(source);
        recordAudit(source, null, SourceAuditEventType.SOURCE_CREATED, null,
                source.getStatus().name(), null, actorSubject);
        return toResponse(source, null);
    }

    @Transactional(readOnly = true)
    public PageResponse<SourceResponse> listPublic(
            String jurisdictionCode,
            String category,
            int page,
            int size
    ) {
        Specification<SourceDocumentEntity> specification = (root, query, builder) ->
                builder.and(
                        builder.equal(root.get("status"), SourceStatus.ACTIVE),
                        builder.isNotNull(root.get("currentVersionId"))
                );
        if (jurisdictionCode != null) {
            String normalizedJurisdiction = Jurisdiction.fromCode(jurisdictionCode).code();
            specification = specification.and((root, query, builder) ->
                    builder.equal(root.get("jurisdiction"), normalizedJurisdiction));
        }
        if (category != null) {
            specification = specification.and((root, query, builder) ->
                    builder.equal(root.get("category"), category.trim()));
        }
        Page<SourceDocumentEntity> result = sourceRepository.findAll(
                specification,
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "title", "id"))
        );
        Map<UUID, SourceVersionEntity> currentVersions = findCurrentVersions(result.getContent());
        List<SourceResponse> responses = result.getContent().stream()
                .map(source -> toResponse(source, currentVersions.get(source.getCurrentVersionId())))
                .toList();
        return new PageResponse<>(
                responses, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<SourceResponse> listAdmin(int page, int size) {
        Page<SourceDocumentEntity> result = sourceRepository.findAll(
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt", "id"))
        );
        Map<UUID, SourceVersionEntity> currentVersions = findCurrentVersions(result.getContent());
        List<SourceResponse> responses = result.getContent().stream()
                .map(source -> toResponse(source, currentVersions.get(source.getCurrentVersionId())))
                .toList();
        return new PageResponse<>(
                responses, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public boolean sourceExists(UUID sourceId) {
        return sourceRepository.existsById(sourceId);
    }

    @Transactional(readOnly = true)
    public SourceResponse getPublic(UUID sourceId) {
        SourceDocumentEntity source = sourceRepository.findById(sourceId)
                .filter(candidate -> candidate.getStatus() == SourceStatus.ACTIVE)
                .filter(candidate -> candidate.getCurrentVersionId() != null)
                .orElseThrow(SourceNotFoundException::new);
        SourceVersionEntity current = versionRepository.findByIdAndSourceDocument_Id(
                        source.getCurrentVersionId(), sourceId)
                .filter(version -> version.getIngestionStatus() == SourceVersionStatus.PUBLISHED)
                .orElseThrow(SourceNotFoundException::new);
        return toResponse(source, current);
    }

    @Transactional(readOnly = true)
    public List<SourceVersionResponse> listPublicVersions(UUID sourceId) {
        SourceResponse ignored = getPublic(sourceId);
        return versionRepository.findBySourceDocument_IdAndIngestionStatusInOrderByVersionNumberDesc(
                        sourceId, PUBLIC_HISTORY_STATUSES)
                .stream()
                .map(SourceDocumentService::toVersionResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SourceVersionResponse> listAdminVersions(UUID sourceId) {
        if (!sourceRepository.existsById(sourceId)) {
            throw new SourceNotFoundException();
        }
        return versionRepository.findBySourceDocument_IdOrderByVersionNumberDesc(sourceId).stream()
                .map(SourceDocumentService::toVersionResponse)
                .toList();
    }

    @Transactional
    public SourceVersionResponse createVersion(
            UUID sourceId,
            CreateSourceVersionRequest request,
            String actorSubject
    ) {
        validateActor(actorSubject);
        SourceDocumentEntity source = lockSource(sourceId);
        ensureNotArchived(source);
        String checksum = checksum(request.content());
        if (versionRepository.existsBySourceDocument_IdAndContentChecksum(sourceId, checksum)) {
            throw new com.example.assistant.exception.DuplicateResourceException(
                    "This source already has a version with the same content"
            );
        }
        int nextVersion = versionRepository.findMaximumVersionNumber(sourceId) + 1;
        SourceVersionEntity version = new SourceVersionEntity(
                UUID.randomUUID(),
                source,
                nextVersion,
                checksum,
                request.content(),
                request.publicationDate()
        );
        versionRepository.saveAndFlush(version);
        recordAudit(source, version.getId(), SourceAuditEventType.VERSION_CREATED,
                null, version.getIngestionStatus().name(), null, actorSubject);
        return toVersionResponse(version);
    }

    @Transactional
    public SourceVersionResponse approveVersion(UUID sourceId, UUID versionId, String actorSubject) {
        validateActor(actorSubject);
        SourceDocumentEntity source = lockSource(sourceId);
        ensureNotArchived(source);
        SourceVersionEntity version = findVersion(sourceId, versionId);
        SourceVersionStatus previous = version.getIngestionStatus();
        version.approve();
        versionRepository.saveAndFlush(version);
        recordAudit(source, versionId, SourceAuditEventType.VERSION_APPROVED,
                previous.name(), version.getIngestionStatus().name(), null, actorSubject);
        return toVersionResponse(version);
    }

    @Transactional
    public SourceVersionResponse publishVersion(UUID sourceId, UUID versionId, String actorSubject) {
        validateActor(actorSubject);
        SourceDocumentEntity source = lockSource(sourceId);
        ensureNotArchived(source);
        SourceVersionEntity version = findVersion(sourceId, versionId);
        if (version.getIngestionStatus() != SourceVersionStatus.APPROVED) {
            throw new InvalidSourceTransitionException();
        }
        UUID previousVersionId = source.getCurrentVersionId();
        if (previousVersionId != null) {
            SourceVersionEntity previous = findVersion(sourceId, previousVersionId);
            previous.supersede();
            versionRepository.saveAndFlush(previous);
        }
        SourceVersionStatus previousStatus = version.getIngestionStatus();
        version.publish();
        versionRepository.saveAndFlush(version);
        source.setCurrentVersion(version.getId());
        sourceRepository.saveAndFlush(source);
        recordAudit(source, versionId, SourceAuditEventType.VERSION_PUBLISHED,
                previousStatus.name(), version.getIngestionStatus().name(), null, actorSubject);
        return toVersionResponse(version);
    }

    @Transactional
    public SourceResponse changeStatus(
            UUID sourceId,
            ChangeSourceStatusRequest request,
            String actorSubject
    ) {
        validateActor(actorSubject);
        SourceDocumentEntity source = lockSource(sourceId);
        SourceStatus previous = source.getStatus();
        if (request.status() == SourceStatus.ACTIVE) {
            UUID currentVersionId = source.getCurrentVersionId();
            if (currentVersionId == null || versionRepository.findByIdAndSourceDocument_Id(
                            currentVersionId, sourceId)
                    .filter(version -> version.getIngestionStatus() == SourceVersionStatus.PUBLISHED)
                    .isEmpty()) {
                throw new InvalidSourceTransitionException();
            }
        }
        source.changeStatus(request.status());
        sourceRepository.saveAndFlush(source);
        recordAudit(source, null, SourceAuditEventType.STATUS_CHANGED,
                previous.name(), source.getStatus().name(), request.reasonCode(), actorSubject);
        return toResponse(source, currentVersionId(source));
    }

    @Transactional
    public void recordAdministrativeOperation(
            UUID sourceId,
            UUID versionId,
            String operation,
            String result,
            String actorSubject
    ) {
        validateActor(actorSubject);
        SourceDocumentEntity source = sourceRepository.findById(sourceId)
                .orElseThrow(SourceNotFoundException::new);
        if (versionId != null) {
            findVersion(sourceId, versionId);
        }
        if (operation == null || !operation.matches("[A-Z][A-Z0-9_]{0,63}")) {
            throw new IllegalArgumentException("Invalid administrative operation");
        }
        String safeResult = result == null ? null : result.replaceAll("[^A-Z0-9_:-]", "");
        if (safeResult != null && safeResult.length() > 64) {
            safeResult = safeResult.substring(0, 64);
        }
        recordAudit(source, versionId, SourceAuditEventType.ADMIN_OPERATION,
                null, safeResult, operation, actorSubject);
    }

    private SourceDocumentEntity lockSource(UUID sourceId) {
        return sourceRepository.findByIdForUpdate(sourceId).orElseThrow(SourceNotFoundException::new);
    }

    private static void ensureNotArchived(SourceDocumentEntity source) {
        if (source.getStatus() == SourceStatus.ARCHIVED) {
            throw new InvalidSourceTransitionException();
        }
    }

    private SourceVersionEntity findVersion(UUID sourceId, UUID versionId) {
        return versionRepository.findByIdAndSourceDocument_Id(versionId, sourceId)
                .orElseThrow(SourceVersionNotFoundException::new);
    }

    private SourceVersionEntity currentVersionId(SourceDocumentEntity source) {
        if (source.getCurrentVersionId() == null) {
            return null;
        }
        return versionRepository.findByIdAndSourceDocument_Id(
                source.getCurrentVersionId(), source.getId()
        ).orElseThrow(SourceVersionNotFoundException::new);
    }

    private Map<UUID, SourceVersionEntity> findCurrentVersions(List<SourceDocumentEntity> sources) {
        List<UUID> currentIds = sources.stream()
                .map(SourceDocumentEntity::getCurrentVersionId)
                .filter(id -> id != null)
                .toList();
        if (currentIds.isEmpty()) {
            return Map.of();
        }
        return versionRepository.findByIdIn(currentIds).stream()
                .collect(Collectors.toMap(SourceVersionEntity::getId, Function.identity()));
    }

    private void recordAudit(
            SourceDocumentEntity source,
            UUID versionId,
            SourceAuditEventType eventType,
            String previousValue,
            String newValue,
            String reasonCode,
            String actorSubject
    ) {
        auditRepository.save(new SourceAuditEventEntity(
                UUID.randomUUID(), source, versionId, eventType,
                previousValue, newValue, reasonCode, actorSubject
        ));
    }

    private static SourceResponse toResponse(SourceDocumentEntity source, SourceVersionEntity current) {
        return new SourceResponse(
                source.getId(),
                source.getTitle(),
                source.getDescription(),
                source.getIssuingOrganization(),
                source.getOfficialUrl(),
                source.getJurisdiction(),
                source.getCategory(),
                source.getPublicationDate(),
                source.getCurrentVersionId(),
                current == null ? null : current.getVersionNumber(),
                current == null ? null : current.getReviewDate(),
                source.getStatus(),
                source.getCreatedAt(),
                source.getUpdatedAt()
        );
    }

    private static SourceVersionResponse toVersionResponse(SourceVersionEntity version) {
        return new SourceVersionResponse(
                version.getId(),
                version.getSourceDocument().getId(),
                version.getVersionNumber(),
                version.getContentChecksum(),
                version.getPublicationDate(),
                version.getReviewDate(),
                version.getIngestionStatus(),
                version.getCreatedAt(),
                version.getUpdatedAt()
        );
    }

    private static String checksum(String content) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(content.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", exception);
        }
    }

    private static String validateAndNormalizeUrl(String value) {
        URI uri = URI.create(value.trim());
        if (!"https".equalsIgnoreCase(uri.getScheme())
                || uri.getHost() == null
                || uri.getUserInfo() != null
                || uri.getFragment() != null) {
            throw new IllegalArgumentException("Invalid official URL");
        }
        return uri.normalize().toASCIIString();
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static void validateActor(String actorSubject) {
        if (actorSubject == null || actorSubject.isBlank() || actorSubject.length() > 255) {
            throw new IllegalArgumentException("Invalid authenticated actor");
        }
    }
}
