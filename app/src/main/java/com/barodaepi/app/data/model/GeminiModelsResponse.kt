package com.barodaepi.app.data.model

import com.google.gson.annotations.SerializedName

/**
 * GET v1beta/models?key=API_KEY 응답
 * 사용자 키로 사용 가능한 Gemini 모델 목록 반환.
 */
data class GeminiModelsResponse(
    @SerializedName("models") val models: List<GeminiModelInfo>?
)

data class GeminiModelInfo(
    @SerializedName("name") val name: String?,                           // "models/gemini-1.5-flash"
    @SerializedName("displayName") val displayName: String?,
    @SerializedName("supportedGenerationMethods")
    val supportedGenerationMethods: List<String>?                        // ["generateContent", ...]
) {
    /** "models/gemini-1.5-flash" → "gemini-1.5-flash" */
    fun shortName(): String? = name?.removePrefix("models/")
}
