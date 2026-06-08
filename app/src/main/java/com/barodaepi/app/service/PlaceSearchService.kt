package com.barodaepi.app.service

import android.util.Log
import com.barodaepi.app.data.api.RetrofitClient
import com.barodaepi.app.data.model.PlaceResult
import com.barodaepi.app.util.Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 장소 검색 서비스 (카카오 로컬 API).
 *
 * - Nominatim 대신 카카오 키워드 검색 사용
 * - 한국 내 장소를 정확하게 검색 (도로명주소, 전화번호 포함)
 * - 위치 기반 정렬 지원
 */
object PlaceSearchService {

    private const val TAG = "PlaceSearchService"
    private val authHeader get() = "KakaoAK ${Constants.KAKAO_REST_API_KEY}"

    /**
     * 키워드 검색.
     * @param query 검색어 (예: "강남역", "오산 경찰서")
     * @param centerLat 중심 위도 (가까운 결과 우선, null이면 전국 검색)
     * @param centerLng 중심 경도
     */
    suspend fun search(
        query: String,
        centerLat: Double? = null,
        centerLng: Double? = null
    ): List<PlaceResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()

        try {
            // 전국 검색 (정확도 우선) — radius 제한 없음
            val response = RetrofitClient.kakaoLocalApi.searchKeyword(
                authorization = authHeader,
                query = query.trim(),
                x = centerLng?.toString(),
                y = centerLat?.toString(),
                radius = null,
                size = 15,
                sort = "accuracy"
            )

            val results = response.documents.orEmpty().mapNotNull { place ->
                val lat = place.y?.toDoubleOrNull() ?: return@mapNotNull null
                val lng = place.x?.toDoubleOrNull() ?: return@mapNotNull null
                val name = place.placeName ?: return@mapNotNull null

                PlaceResult(
                    name = name,
                    fullAddress = place.roadAddressName
                        ?: place.addressName
                        ?: "",
                    latitude = lat,
                    longitude = lng
                )
            }

            Log.d(TAG, "검색 '$query' → ${results.size}건")
            results
        } catch (e: Exception) {
            Log.e(TAG, "카카오 키워드 검색 실패: ${e.message}", e)
            emptyList()
        }
    }

    /**
     * 좌표 → 주소 변환 (역지오코딩).
     * 카카오 로컬 API의 좌표-주소 변환 사용.
     */
    suspend fun reverseGeocode(lat: Double, lng: Double): String? = withContext(Dispatchers.IO) {
        try {
            // 좌표 근처 장소로 대략적 주소 파악
            val response = RetrofitClient.kakaoLocalApi.searchKeyword(
                authorization = authHeader,
                query = "주변",
                x = lng.toString(),
                y = lat.toString(),
                radius = 500,
                size = 1
            )
            response.documents?.firstOrNull()?.addressName
        } catch (e: Exception) {
            Log.e(TAG, "역지오코딩 실패", e)
            null
        }
    }
}
