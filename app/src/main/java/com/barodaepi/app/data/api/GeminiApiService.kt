package com.barodaepi.app.data.api

import com.barodaepi.app.data.model.GeminiModelsResponse
import com.barodaepi.app.data.model.GeminiRequest
import com.barodaepi.app.data.model.GeminiResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Google Gemini REST API
 *
 * 인증 방식:
 *  - AIzaSy... 키: ?key={apiKey} (쿼리 파라미터)
 *  - AQ... 키: x-goog-api-key 헤더
 */
interface GeminiApiService {

    // ── ?key= 방식 (기존 AIzaSy 키용) ──

    @Headers("Content-Type: application/json")
    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContent(
        @Path("model") model: String,
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse

    @Headers("Content-Type: application/json")
    @POST("v1/models/{model}:generateContent")
    suspend fun generateContentV1(
        @Path("model") model: String,
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse

    @GET("v1beta/models")
    suspend fun listModels(@Query("key") apiKey: String): GeminiModelsResponse

    // ── x-goog-api-key 헤더 방식 (새 AQ. 키용) ──

    @Headers("Content-Type: application/json")
    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContentHeader(
        @Path("model") model: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse

    @Headers("Content-Type: application/json")
    @POST("v1/models/{model}:generateContent")
    suspend fun generateContentV1Header(
        @Path("model") model: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse

    @GET("v1beta/models")
    suspend fun listModelsHeader(@Header("x-goog-api-key") apiKey: String): GeminiModelsResponse
}
