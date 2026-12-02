package dev.langchain4j.model.googleai;

import dev.langchain4j.model.googleai.GeminiGenerateContentResponse.GeminiCandidate.GeminiFinishReason;
import dev.langchain4j.model.output.FinishReason;

class FinishReasonMapper {
    static FinishReason fromGFinishReasonToFinishReason(GeminiFinishReason geminiFinishReason) {
        return switch (geminiFinishReason) {
            case STOP -> FinishReason.STOP;
            case BLOCKLIST, PROHIBITED_CONTENT, RECITATION, SPII, SAFETY, LANGUAGE, IMAGE_SAFETY, IMAGE_PROHIBITED_CONTENT, IMAGE_RECITATION ->
                FinishReason.CONTENT_FILTER;
            case MAX_TOKENS, CONTINUATION -> FinishReason.LENGTH;
            case MALFORMED_FUNCTION_CALL, UNEXPECTED_TOOL_CALL, TOO_MANY_TOOL_CALLS, MISSING_THOUGHT_SIGNATURE, MALFORMED_RESPONSE, ESCALATION,
                 IMAGE_OTHER, NO_IMAGE, FINISH_REASON_UNSPECIFIED, OTHER -> FinishReason.OTHER;
        };
    }
}
