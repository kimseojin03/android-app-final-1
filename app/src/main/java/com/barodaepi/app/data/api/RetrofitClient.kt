package com.barodaepi.app.data.api

import com.barodaepi.app.util.Constants
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Retrofit 싱글톤.
 * - Gemini / 공공데이터 / 재난문자 / 카카오 로컬 API
 */
object RetrofitClient {

    private val logging by lazy {
        HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private fun build(baseUrl: String): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val geminiApi: GeminiApiService by lazy {
        build(Constants.GEMINI_BASE_URL).create(GeminiApiService::class.java)
    }

    val publicDataApi: PublicDataApiService by lazy {
        build(Constants.PUBLIC_DATA_BASE_URL).create(PublicDataApiService::class.java)
    }

    val disasterMsgApi: PublicDataApiService by lazy {
        build(Constants.DISASTER_MSG_BASE_URL).create(PublicDataApiService::class.java)
    }

    /** 카카오 로컬 API (장소/시설 검색) */
    val kakaoLocalApi: KakaoLocalApiService by lazy {
        build("https://dapi.kakao.com/").create(KakaoLocalApiService::class.java)
    }
}
