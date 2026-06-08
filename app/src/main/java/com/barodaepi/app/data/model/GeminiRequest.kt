package com.barodaepi.app.data.model

import com.google.gson.annotations.SerializedName

/**
 * Gemini REST API 요청 바디
 *
 * POST https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=API_KEY
 * Body:
 *  {
 *    "contents": [{ "parts": [{ "text": "..." }] }],
 *    "generationConfig": { "temperature": 0.2, "maxOutputTokens": 512 }
 *  }
 */
data class GeminiRequest(
    @SerializedName("contents") val contents: List<Content>,
    @SerializedName("generationConfig") val generationConfig: GenerationConfig? = GenerationConfig()
) {
    data class Content(
        @SerializedName("parts") val parts: List<Part>,
        @SerializedName("role") val role: String = "user"
    )

    data class Part(
        @SerializedName("text") val text: String
    )

    data class GenerationConfig(
        @SerializedName("temperature") val temperature: Double = 0.7,
        @SerializedName("maxOutputTokens") val maxOutputTokens: Int = 2048,
        @SerializedName("topP") val topP: Double = 0.95
    )

    companion object {
        /** 단문 텍스트 한 줄로 요청을 만드는 헬퍼 */
        fun ofText(prompt: String): GeminiRequest = GeminiRequest(
            contents = listOf(Content(parts = listOf(Part(text = prompt))))
        )
    }
}
