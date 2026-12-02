package dev.langchain4j.model.googleai;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonEnumDefaultValue;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
record GeminiGenerateContentResponse(
        @JsonProperty("responseId") String responseId,
        @JsonProperty("modelVersion") String modelVersion,
        @JsonProperty("candidates") List<GeminiCandidate> candidates,
        @JsonProperty("usageMetadata") GeminiUsageMetadata usageMetadata,
        @JsonProperty("groundingMetadata") GroundingMetadata groundingMetadata) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GeminiCandidate(
            @JsonProperty("content") GeminiContent content,
            @JsonProperty("finishReason") GeminiFinishReason finishReason,
            @JsonProperty("urlContextMetadata") GeminiUrlContextMetadata urlContextMetadata,
            @JsonProperty("groundingMetadata") GroundingMetadata groundingMetadata) {
        enum GeminiFinishReason {
            @JsonEnumDefaultValue
            FINISH_REASON_UNSPECIFIED,
            STOP,
            MAX_TOKENS,
            SAFETY,
            RECITATION,
            LANGUAGE,
            OTHER,
            BLOCKLIST,
            PROHIBITED_CONTENT,
            SPII,
            MALFORMED_FUNCTION_CALL,
            IMAGE_SAFETY,
            IMAGE_PROHIBITED_CONTENT,
            IMAGE_RECITATION,
            IMAGE_OTHER,
            NO_IMAGE,
            UNEXPECTED_TOOL_CALL,
            TOO_MANY_TOOL_CALLS,
            MISSING_THOUGHT_SIGNATURE,
            MALFORMED_RESPONSE,
            ESCALATION,
            CONTINUATION
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GeminiUrlContextMetadata(
            @JsonProperty("urlMetadata") List<GeminiUrlMetadata> urlMetadata) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GeminiUrlMetadata(
            @JsonProperty("retrievedUrl") String retrievedUrl,
            @JsonProperty("urlRetrievalStatus") GeminiUrlRetrievalStatus urlRetrievalStatus) {}

    enum GeminiUrlRetrievalStatus {
        URL_RETRIEVAL_STATUS_UNSPECIFIED,
        URL_RETRIEVAL_STATUS_SUCCESS,
        URL_RETRIEVAL_STATUS_ERROR,
        URL_RETRIEVAL_STATUS_PAYWALL,
        URL_RETRIEVAL_STATUS_UNSAFE
    }
}
