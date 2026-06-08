package com.barodaepi.app.data.api

import com.barodaepi.app.data.model.KakaoSearchResponse
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

/**
 * 카카오 로컬 API (장소 검색).
 *
 * - 키워드 검색: 특정 이름/유형으로 검색 (예: "오산 경찰서")
 * - 카테고리 검색: 카테고리 코드로 주변 시설 검색 (예: HP8=병원)
 *
 * 카테고리 코드:
 *   HP8 = 병원, PM9 = 약국, PO3 = 공공기관, SW8 = 지하철역 등
 *
 * 인증: Authorization: KakaoAK {REST_API_KEY}
 */
interface KakaoLocalApiService {

    @GET("v2/local/search/keyword.json")
    suspend fun searchKeyword(
        @Header("Authorization") authorization: String,
        @Query("query") query: String,
        @Query("x") x: String? = null,
        @Query("y") y: String? = null,
        @Query("radius") radius: Int? = null,
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 15,
        @Query("sort") sort: String = "distance"
    ): KakaoSearchResponse

    @GET("v2/local/search/category.json")
    suspend fun searchCategory(
        @Header("Authorization") authorization: String,
        @Query("category_group_code") categoryGroupCode: String,
        @Query("x") x: String,
        @Query("y") y: String,
        @Query("radius") radius: Int = 10000,
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 15,
        @Query("sort") sort: String = "distance"
    ): KakaoSearchResponse
}
