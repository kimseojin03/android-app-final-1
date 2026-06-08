package com.barodaepi.app.service

import android.content.Context
import android.util.Log
import com.barodaepi.app.data.model.FacilityItem
import com.barodaepi.app.util.Constants
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 앱 assets/ 에 번들된 한국 주요 시설 데이터 (오프라인 우선 폴백).
 *
 * 데이터: korea_facilities.json
 *  - 응급의료기관 56개 (권역·지역응급의료센터 + 주요 상급종합병원)
 *  - 경찰서·지구대 30개
 *  - 소방서·119안전센터 26개
 *  - 시청·구청 (대피소) 30개
 *
 * **진짜 시설명 + 진짜 좌표 + 진짜 전화번호** → 길안내 시 카카오맵/구글맵에서 정확히 검색됨.
 */
object StaticFacilitiesService {

    private const val TAG = "StaticFacilities"
    private var cached: KoreaFacilities? = null

    private data class FacilityEntry(
        @SerializedName("name") val name: String,
        @SerializedName("lat") val lat: Double,
        @SerializedName("lng") val lng: Double,
        @SerializedName("addr") val addr: String?,
        @SerializedName("tel") val tel: String?
    )

    private data class KoreaFacilities(
        @SerializedName("emergency") val emergency: List<FacilityEntry>?,
        @SerializedName("police") val police: List<FacilityEntry>?,
        @SerializedName("fire") val fire: List<FacilityEntry>?,
        @SerializedName("shelter") val shelter: List<FacilityEntry>?
    )

    /** assets/korea_facilities.json 로드 (한 번만 읽고 캐시) */
    private suspend fun load(context: Context): KoreaFacilities? = withContext(Dispatchers.IO) {
        cached?.let { return@withContext it }
        try {
            val text = context.assets.open("korea_facilities.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = Gson().fromJson(text, KoreaFacilities::class.java)
            cached = parsed
            Log.d(TAG, "✓ 로드 완료 — 응급실 ${parsed.emergency?.size}, 경찰 ${parsed.police?.size}, 소방 ${parsed.fire?.size}, 대피소 ${parsed.shelter?.size}")
            parsed
        } catch (e: Exception) {
            Log.e(TAG, "assets/korea_facilities.json 로드 실패", e)
            null
        }
    }

    suspend fun fetchNearby(
        context: Context,
        category: String,
        userLat: Double,
        userLng: Double,
        limit: Int = 20,
        radiusMeters: Double = 5000.0
    ): List<FacilityItem> = withContext(Dispatchers.IO) {
        val data = load(context) ?: return@withContext emptyList()
        val entries: List<FacilityEntry> = when (category) {
            Constants.FACILITY_EMERGENCY -> data.emergency.orEmpty()
            Constants.FACILITY_POLICE -> data.police.orEmpty()
            Constants.FACILITY_FIRE -> data.fire.orEmpty()
            Constants.FACILITY_SHELTER -> data.shelter.orEmpty()
            else -> emptyList()
        }

        entries.map { e ->
            FacilityItem(
                id = "static_${category}_${e.name}",
                name = e.name,
                address = e.addr ?: "",
                latitude = e.lat,
                longitude = e.lng,
                tel = e.tel,
                category = category,
                extra = "공식 데이터"
            ) to ShelterService.distanceMeters(userLat, userLng, e.lat, e.lng)
        }
            .filter { it.second <= radiusMeters }
            .sortedBy { it.second }
            .take(limit)
            .map { it.first }
    }
}
