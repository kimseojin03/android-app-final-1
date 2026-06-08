package com.barodaepi.app.service

import android.util.Log
import com.barodaepi.app.data.api.RetrofitClient
import com.barodaepi.app.data.model.FacilityItem
import com.barodaepi.app.data.model.KakaoPlace
import com.barodaepi.app.util.Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 시설 조회 통합 서비스.
 *
 * 검색 소스:
 *   1) 카카오 로컬 API — 응급실, 병원, 경찰서, 소방서 (한국 POI 정확)
 *   2) 공공데이터포털 API — 대피소 (정부 지정 시설, 카카오에 없는 데이터)
 *   3) 카카오 키워드 보충 — 대피소도 카카오에서 추가 검색
 */
object ShelterService {

    private const val TAG = "ShelterService"
    private val kakaoAuth get() = "KakaoAK ${Constants.KAKAO_REST_API_KEY}"

    private const val DEFAULT_RADIUS_M = 5_000
    private const val MAX_RADIUS_M = 20_000

    suspend fun fetchNearby(
        context: android.content.Context? = null,
        category: String,
        userLat: Double,
        userLng: Double,
        limit: Int = 30,
        radiusMeters: Double = DEFAULT_RADIUS_M.toDouble()
    ): List<FacilityItem> = withContext(Dispatchers.IO) {

        val combined = mutableListOf<FacilityItem>()
        val seenKeys = mutableSetOf<String>()

        fun addUnique(items: List<FacilityItem>) {
            for (item in items) {
                val key = "${item.name}_${"%.4f".format(item.latitude)}_${"%.4f".format(item.longitude)}"
                if (seenKeys.add(key)) combined.add(item)
            }
        }

        val radius = radiusMeters.toInt().coerceIn(1000, MAX_RADIUS_M)

        // ── 대피소: assets 번들 데이터 (17,000+ 정부 지정 시설) ──
        if (category == Constants.FACILITY_SHELTER && context != null) {
            try {
                val govShelters = ShelterDataService.fetchNearby(
                    context, userLat, userLng, radius.toDouble(), limit
                )
                addUnique(govShelters)
                Log.d(TAG, "✅ SHELTER 정부데이터: ${govShelters.size}개")
            } catch (e: Exception) {
                Log.e(TAG, "정부 대피소 데이터 실패: ${e.message}")
            }
        }

        // ── 카카오 로컬 API 검색 ──
        try {
            val kakaoResults = searchKakao(category, userLat, userLng, radius)
            addUnique(kakaoResults)
            Log.d(TAG, "✅ $category 카카오: ${kakaoResults.size}개")
        } catch (e: Exception) {
            Log.e(TAG, "카카오($category) 실패: ${e.message}")
        }

        // ── 결과 적으면 반경 확대 ──
        if (combined.size < 5 && radius < MAX_RADIUS_M) {
            val expanded = (radius * 3).coerceAtMost(MAX_RADIUS_M)
            try {
                if (category == Constants.FACILITY_SHELTER && context != null) {
                    addUnique(ShelterDataService.fetchNearby(
                        context, userLat, userLng, expanded.toDouble(), limit
                    ))
                }
                addUnique(searchKakao(category, userLat, userLng, expanded))
                Log.d(TAG, "✅ $category 확대(${expanded}m): 총 ${combined.size}개")
            } catch (_: Exception) {}
        }

        if (combined.isEmpty()) {
            Log.w(TAG, "⚠ $category : 시설 없음")
        }

        combined
            .sortedBy { distanceMeters(userLat, userLng, it.latitude, it.longitude) }
            .take(limit)
    }

    // =================================================================
    // (미사용) 공공데이터포털 API — 500 에러로 비활성화, assets 번들 사용
    // =================================================================

    @Suppress("unused")
    private suspend fun fetchSheltersFromPublicData(
        lat: Double, lng: Double, radiusM: Double
    ): List<FacilityItem> {
        val results = mutableListOf<FacilityItem>()

        // 1) 민방위 대피소 — 전국 데이터를 여러 페이지로 받아서 거리 필터링
        try {
            for (page in 1..10) { // 최대 10페이지 × 1000건 = 10000건
                val res = RetrofitClient.publicDataApi.getShelters(
                    serviceKey = Constants.SHELTER_API_KEY,
                    pageNo = page, numOfRows = 1000
                )
                if (!res.isSuccessful) {
                    Log.w(TAG, "  민방위 대피소 HTTP ${res.code()} (p$page)")
                    break
                }
                val items = res.body()?.response?.body?.items?.item.orEmpty()
                if (items.isEmpty()) break

                for (dto in items) {
                    val sLat = dto.lat ?: continue
                    val sLng = dto.lng ?: continue
                    val name = dto.name ?: continue
                    val dist = distanceMeters(lat, lng, sLat, sLng)
                    if (dist <= radiusM) {
                        results.add(FacilityItem(
                            id = "pub_shelter_${name}_${"%.5f".format(sLat)}",
                            name = name,
                            address = dto.roadAddr ?: "",
                            latitude = sLat, longitude = sLng,
                            category = Constants.FACILITY_SHELTER,
                            extra = dto.typeName ?: dto.typeName2 ?: dto.typeName3 ?: "민방위대피소"
                        ))
                    }
                }
                Log.d(TAG, "  민방위 p$page: ${items.size}건 수신, 반경 내 누적 ${results.size}건")

                // 충분히 찾았으면 중단
                if (results.size >= 30) break
                // 마지막 페이지면 중단
                val total = res.body()?.response?.body?.totalCount ?: 0
                if (page * 1000 >= total) break
            }
        } catch (e: Exception) {
            Log.e(TAG, "  민방위 대피소 예외: ${e.message}")
        }

        // 2) 지진해일 대피소 (해안가)
        try {
            val res = RetrofitClient.publicDataApi.getTsunamiShelters(
                serviceKey = Constants.SHELTER_API_KEY,
                pageNo = 1, numOfRows = 500
            )
            if (res.isSuccessful) {
                val items = res.body()?.response?.body?.items?.item.orEmpty()
                var added = 0
                for (dto in items) {
                    val sLat = dto.lat ?: continue
                    val sLng = dto.lng ?: continue
                    val name = dto.name ?: continue
                    if (distanceMeters(lat, lng, sLat, sLng) <= radiusM) {
                        results.add(FacilityItem(
                            id = "pub_tsunami_${name}_${"%.5f".format(sLat)}",
                            name = name,
                            address = dto.roadAddr ?: "",
                            latitude = sLat, longitude = sLng,
                            category = Constants.FACILITY_SHELTER,
                            extra = "지진해일대피소"
                        ))
                        added++
                    }
                }
                if (added > 0) Log.d(TAG, "  지진해일: ${added}건")
            }
        } catch (e: Exception) {
            Log.e(TAG, "  지진해일 예외: ${e.message}")
        }

        Log.d(TAG, "✅ 공공데이터 대피소 총 ${results.size}건")
        return results
    }

    // =================================================================
    // 카카오 로컬 API — 카테고리/키워드 검색
    // =================================================================

    private suspend fun searchKakao(
        category: String, lat: Double, lng: Double, radiusM: Int
    ): List<FacilityItem> {
        val results = mutableListOf<FacilityItem>()

        // 카테고리 검색
        val catCode = kakaoGroupCodeFor(category)
        if (catCode != null) {
            for (page in 1..3) {
                try {
                    val res = RetrofitClient.kakaoLocalApi.searchCategory(
                        authorization = kakaoAuth,
                        categoryGroupCode = catCode,
                        x = lng.toString(), y = lat.toString(),
                        radius = radiusM, page = page, size = 15, sort = "distance"
                    )
                    results.addAll(res.documents.orEmpty().mapNotNull { it.toFacilityItem(category) })
                    if (res.meta?.isEnd == true || res.documents.isNullOrEmpty()) break
                } catch (e: Exception) {
                    Log.e(TAG, "카카오 카테고리($catCode) p$page: ${e.message}"); break
                }
            }
        }

        // 키워드 검색
        for (keyword in kakaoKeywordsFor(category)) {
            for (page in 1..2) {
                try {
                    val res = RetrofitClient.kakaoLocalApi.searchKeyword(
                        authorization = kakaoAuth,
                        query = keyword,
                        x = lng.toString(), y = lat.toString(),
                        radius = radiusM, page = page, size = 15, sort = "distance"
                    )
                    results.addAll(res.documents.orEmpty().mapNotNull { it.toFacilityItem(category) })
                    if (res.meta?.isEnd == true || res.documents.isNullOrEmpty()) break
                } catch (e: Exception) {
                    Log.e(TAG, "카카오 키워드('$keyword') p$page: ${e.message}"); break
                }
            }
        }

        return results.distinctBy { "${it.name}_${"%.4f".format(it.latitude)}_${"%.4f".format(it.longitude)}" }
    }

    // =================================================================
    // 카카오 검색 설정
    // =================================================================

    private fun kakaoGroupCodeFor(category: String): String? = when (category) {
        Constants.FACILITY_EMERGENCY -> "HP8"
        Constants.FACILITY_HOSPITAL -> "HP8"
        else -> null
    }

    private fun kakaoKeywordsFor(category: String): List<String> = when (category) {
        Constants.FACILITY_EMERGENCY -> listOf("응급실", "응급의료센터")
        Constants.FACILITY_HOSPITAL -> listOf("종합병원", "병원", "의료원")
        Constants.FACILITY_POLICE -> listOf("경찰서", "지구대", "파출소")
        Constants.FACILITY_FIRE -> listOf("소방서", "119안전센터", "119구급대")
        Constants.FACILITY_SHELTER -> listOf(
            "대피소", "민방위대피소", "재난대피소", "지진옥외대피장소",
            "비상대피", "긴급대피", "민방위 대피"
        )
        else -> emptyList()
    }

    private val policeKeywords = listOf("경찰", "지구대", "파출소")

    private fun KakaoPlace.toFacilityItem(category: String): FacilityItem? {
        val lat = y?.toDoubleOrNull() ?: return null
        val lng = x?.toDoubleOrNull() ?: return null
        val name = placeName ?: return null
        val combinedName = (name + (categoryName ?: "")).lowercase()

        // 필터링
        if (category == Constants.FACILITY_EMERGENCY && !combinedName.contains("응급")) return null
        if (category == Constants.FACILITY_POLICE && policeKeywords.none { combinedName.contains(it) }) return null
        if (category == Constants.FACILITY_SHELTER) {
            if (listOf("대피", "쉼터", "피난").none { combinedName.contains(it) }) return null
        }

        return FacilityItem(
            id = "kakao_${id ?: "${lat}_${lng}"}",
            name = name,
            address = roadAddressName ?: addressName ?: "",
            latitude = lat, longitude = lng,
            tel = phone?.takeIf { it.isNotBlank() } ?: defaultTelFor(category),
            category = category,
            extra = categoryName ?: ""
        )
    }

    private fun defaultTelFor(category: String): String = when (category) {
        Constants.FACILITY_EMERGENCY -> "119"
        Constants.FACILITY_POLICE -> "112"
        Constants.FACILITY_FIRE -> "119"
        else -> ""
    }

    // =================================================================
    // 거리 계산 (Haversine)
    // =================================================================
    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2.0) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLng / 2).pow(2.0)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }
}
