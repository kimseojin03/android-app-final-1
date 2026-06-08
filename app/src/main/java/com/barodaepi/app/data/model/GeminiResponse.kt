package com.barodaepi.app.data.model

import com.google.gson.annotations.SerializedName

/**
 * Gemini API 응답 바디.
 * 응답 구조:
 *  {
 *    "candidates": [
 *      { "content": { "parts": [{ "text": "..." }] }, "finishReason": "STOP" }
 *    ]
 *  }
 */
data class GeminiResponse(
    @SerializedName("candidates") val candidates: List<Candidate>? = null,
    @SerializedName("promptFeedback") val promptFeedback: PromptFeedback? = null
) {
    data class Candidate(
        @SerializedName("content") val content: Content?,
        @SerializedName("finishReason") val finishReason: String?
    )

    data class Content(
        @SerializedName("parts") val parts: List<Part>?,
        @SerializedName("role") val role: String?
    )

    data class Part(
        @SerializedName("text") val text: String?
    )

    data class PromptFeedback(
        @SerializedName("blockReason") val blockReason: String?
    )

    /** 첫 번째 candidate 의 text 추출 (없으면 빈 문자열) */
    fun text(): String =
        candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text.orEmpty()
}
