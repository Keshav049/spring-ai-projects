package com.example.assistant.source;

import com.example.assistant.security.ApiSecurityErrorHandler;
import com.example.assistant.security.SourceSecurityConfiguration;
import com.example.assistant.source.api.AdminSourceController;
import com.example.assistant.source.api.SourceResponse;
import com.example.assistant.source.api.PageResponse;
import com.example.assistant.source.domain.SourceStatus;
import com.example.assistant.source.service.SourceDocumentService;
import com.example.assistant.source.ingestion.SourceIngestionService;
import com.example.assistant.source.embedding.SourceChunkEmbeddingMaintenanceService;
import com.example.assistant.source.ingestion.SourceIngestionAttemptJpaRepository;
import com.example.assistant.source.ingestion.SourceIngestionAttemptEntity;
import com.example.assistant.source.ingestion.IngestionAttemptStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminSourceController.class)
@Import({SourceSecurityConfiguration.class, ApiSecurityErrorHandler.class})
@TestPropertySource(properties = "app.security.jwt.issuer-uri=https://issuer.example.test")
class AdminSourceSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SourceDocumentService sourceService;

    @MockBean
    private SourceIngestionService ingestionService;

    @MockBean
    private SourceChunkEmbeddingMaintenanceService embeddingMaintenanceService;

    @MockBean
    private SourceIngestionAttemptJpaRepository ingestionAttemptRepository;

    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void deniesUnauthenticatedAdminRequestsWithStructuredError() throws Exception {
        mockMvc.perform(post("/api/v1/admin/sources")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.path").value("/api/v1/admin/sources"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/admin/sources"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void permitsContentEditorToReadAdministrativeSourceListing() throws Exception {
        when(sourceService.listAdmin(0, 50)).thenReturn(new PageResponse<>(List.of(), 0, 50, 0, 0));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/admin/sources")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CONTENT_EDITOR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void ingestionStatusIsRoleProtectedAndDoesNotExposeUploadFileName() throws Exception {
        UUID sourceId = UUID.randomUUID();
        SourceIngestionAttemptEntity attempt = new SourceIngestionAttemptEntity(
                UUID.randomUUID(), sourceId, null, "0".repeat(64), "citizen-name.pdf",
                "application/pdf", IngestionAttemptStatus.FAILED, "UNSUPPORTED_FILE_TYPE"
        );
        when(sourceService.sourceExists(sourceId)).thenReturn(true);
        when(ingestionAttemptRepository.findTop50BySourceDocumentIdOrderByCreatedAtDesc(sourceId))
                .thenReturn(List.of(attempt));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/admin/sources/{sourceId}/ingestion-attempts", sourceId)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CONTENT_EDITOR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("FAILED"))
                .andExpect(jsonPath("$[0].errorCode").value("UNSUPPORTED_FILE_TYPE"))
                .andExpect(jsonPath("$[0].fileName").doesNotExist());
    }

    @Test
    void permitsContentEditorToCreateSourceAndUsesTokenSubjectForAudit() throws Exception {
        UUID id = UUID.randomUUID();
        SourceResponse response = new SourceResponse(
                id, "Public service", null, "Public Authority",
                "https://services.example.gov.in/public-service",
                "IN", "benefits", null, null, null, null,
                SourceStatus.SUSPENDED, Instant.now(), Instant.now()
        );
        when(sourceService.create(any(), eq("editor-subject"))).thenReturn(response);

        mockMvc.perform(post("/api/v1/admin/sources")
                        .with(jwt().jwt(token -> token.subject("editor-subject"))
                                .authorities(new SimpleGrantedAuthority("ROLE_CONTENT_EDITOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Public service",
                                  "issuingOrganization": "Public Authority",
                                  "officialUrl": "https://services.example.gov.in/public-service",
                                  "jurisdiction": "IN",
                                  "category": "benefits"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/sources/" + id))
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        verify(sourceService).create(any(), eq("editor-subject"));
    }

    @Test
    void rejectsNonHttpsSourceUrlsDuringRequestValidation() throws Exception {
        mockMvc.perform(post("/api/v1/admin/sources")
                        .with(jwt().jwt(token -> token.subject("editor-subject"))
                                .authorities(new SimpleGrantedAuthority("ROLE_CONTENT_EDITOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Public service",
                                  "issuingOrganization": "Public Authority",
                                  "officialUrl": "http://services.example.gov.in/public-service",
                                  "jurisdiction": "IN",
                                  "category": "benefits"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.officialUrl").exists());
    }

    @Test
    void contentEditorCannotChangeSourceStatus() throws Exception {
        mockMvc.perform(patch("/api/v1/admin/sources/{sourceId}/status", UUID.randomUUID())
                        .with(jwt().jwt(token -> token.subject("editor-subject"))
                                .authorities(new SimpleGrantedAuthority("ROLE_CONTENT_EDITOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"ACTIVE","reasonCode":"VERIFIED"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));
    }

    @Test
    void permitsContentEditorToRetryEmbeddingsForAVersion() throws Exception {
        UUID sourceId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        when(embeddingMaintenanceService.retryMissingOrOutdated(
                sourceId, versionId, "editor-subject"
        )).thenReturn(2);

        mockMvc.perform(post(
                        "/api/v1/admin/sources/{sourceId}/versions/{versionId}/embeddings/retry",
                        sourceId,
                        versionId
                )
                        .with(jwt().jwt(token -> token.subject("editor-subject"))
                                .authorities(new SimpleGrantedAuthority("ROLE_CONTENT_EDITOR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceId").value(sourceId.toString()))
                .andExpect(jsonPath("$.sourceVersionId").value(versionId.toString()))
                .andExpect(jsonPath("$.regeneratedChunkCount").value(2));

        verify(embeddingMaintenanceService).retryMissingOrOutdated(
                sourceId, versionId, "editor-subject"
        );
    }

    @Test
    void mapsOnlyValidRoleCodesFromConfiguredJwtClaim() {
        JwtAuthenticationConverterFixture fixture = new JwtAuthenticationConverterFixture();
        Jwt token = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject("editor")
                .claim("roles", List.of("ADMIN", "content_editor", "not a role"))
                .build();

        assertThat(fixture.authorities(token))
                .extracting("authority")
                .containsExactly("ROLE_ADMIN");
    }

    private static final class JwtAuthenticationConverterFixture {
        private List<org.springframework.security.core.GrantedAuthority> authorities(Jwt jwt) {
            return new SourceSecurityConfiguration()
                    .sourceJwtAuthenticationConverter("roles")
                    .convert(jwt)
                    .getAuthorities()
                    .stream()
                    .toList();
        }
    }
}
