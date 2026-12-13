export type CivicDeskLanguage = "en" | "hi" | "mr" | "auto";
export type CivicDeskAnswerStatus =
  | "ANSWERED"
  | "INSUFFICIENT_EVIDENCE"
  | "SOURCE_UNAVAILABLE"
  | "PROCESSING_ERROR";
export type CivicDeskFeedbackType =
  | "HELPFUL"
  | "NOT_HELPFUL"
  | "INCORRECT_INFORMATION"
  | "MISSING_INFORMATION"
  | "INCORRECT_CITATION";
export type SourceStatus = "ACTIVE" | "SUSPENDED" | "ARCHIVED";
export type SourceVersionStatus =
  | "READY_FOR_REVIEW"
  | "APPROVED"
  | "PUBLISHED"
  | "SUPERSEDED"
  | "REJECTED";

export interface CivicDeskChatRequest {
  question: string;
  language?: CivicDeskLanguage;
}

export interface CivicDeskCitation {
  chunkId: string;
  sourceId: string;
  sourceVersionId: string;
  documentTitle: string;
  issuingOrganization: string;
  officialUrl: string;
  sectionHeading: string | null;
  pageNumber: number | null;
  publicationDate: string | null;
  lastReviewedDate: string | null;
}

export interface CivicDeskChatResponse {
  answer: string;
  language: string;
  status: CivicDeskAnswerStatus;
  citations: CivicDeskCitation[];
  insufficientEvidenceExplanation: string | null;
  requestId: string;
  tokenUsage: CivicDeskTokenUsage | null;
  providerLatencyMillis: number | null;
  evidenceValidationNote: string | null;
  detectedLanguage: string;
  requestedLanguage: string;
  answerLanguage: string;
}

export interface CivicDeskTokenUsage {
  promptTokens: number | null;
  completionTokens: number | null;
  totalTokens: number | null;
}

export interface CivicDeskFeedbackRequest {
  requestId: string;
  type: CivicDeskFeedbackType;
  explanation?: string | null;
}

export interface CivicDeskFeedbackResponse {
  id: string;
  requestId: string;
  type: CivicDeskFeedbackType;
  createdAt: string;
}

export interface CreateSourceRequest {
  title: string;
  description?: string | null;
  issuingOrganization: string;
  officialUrl: string;
  jurisdiction: string;
  category: string;
  publicationDate?: string | null;
}

export interface CreateSourceVersionRequest {
  content: string;
  publicationDate?: string | null;
}

export interface ChangeSourceStatusRequest {
  status: SourceStatus;
  reasonCode: string;
}

export interface SourceResponse {
  id: string;
  title: string;
  description: string | null;
  issuingOrganization: string;
  officialUrl: string;
  jurisdiction: string;
  category: string;
  publicationDate: string | null;
  currentVersionId: string | null;
  currentVersionNumber: number | null;
  lastReviewedDate: string | null;
  status: SourceStatus;
  createdAt: string;
  updatedAt: string;
}

export interface SourceVersionResponse {
  id: string;
  sourceId: string;
  versionNumber: number;
  publicationDate: string | null;
  reviewDate: string | null;
  status: SourceVersionStatus;
  contentChecksum: string;
  createdAt: string;
  updatedAt: string;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AdminIngestionAttemptResponse {
  id: string;
  sourceVersionId: string | null;
  status: "SUCCEEDED" | "FAILED";
  errorCode: string | null;
  createdAt: string;
}

export interface SourceChunkResponse {
  id: string;
  sourceId: string;
  sourceVersionId: string;
  sequence: number;
  heading: string | null;
  pageNumber: number | null;
  text: string;
  characterCount: number;
  tokenCount: number | null;
  createdAt: string;
}

export interface SourceIngestionResponse {
  sourceId: string;
  version: SourceVersionResponse;
  format: string;
  inputChecksum: string;
  chunkCount: number;
}
