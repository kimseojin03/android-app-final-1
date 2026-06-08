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
 * 공공데이터 민방위대피시설 (assets/shelters_korea.json).
 *
 * 전국 17,000+ 곳의 정부 지정 대피소를 좌표 기반으로 검색.
 * - 아파트 지하주차장, 빌딩 지하, 학교 등 실제 민방위 대피시설
 * - 시설명, 주소, 좌표, 수용인원, 지상/지하 정보 포함
 * - 한 번 로드 후 메모리 캐시 → 빠른 거리 필터링
 */
object ShelterDataService {

    private const val TAG = "ShelterData"

    private data class ShelterEntry(
        @SerializedName("name") val name: String,
        @SerializedName("lat") val lat: Double,
        @SerializedName("lng") val lng: Double,
        @SerializedName("addr") val addr: String?,
        @SerializedName("type") val type: String?,
        @SerializedName("loc") val loc: String?,
        @SerializedName("cap") val cap: String?
    )

    @Volatile
    private var cachedShelters: List<ShelterEntry>? = null

    private suspend fun loadAll(context: Context): List<ShelterEntry> = withContext(Dispatchers.IO) {
        cachedShelters?.let { return@withContext it }
        try {
            val text = context.assets.open("shelters_korea.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val arr = Gson().fromJson(text, Array<ShelterEntry>::class.java).toList()
            cachedShelters = arr
            Log.d(TAG, "✅ 전국 대피소 ${arr.size}개 로드 완료")
            arr
        } catch (e: Exception) {
            Log.e(TAG, "대피소 데이터 로드 실패", e)
            emptyList()
        }
    }

    /**
     * 현재 위치 기준 반경 내 대피소 검색.
     */
    suspend fun fetchNearby(
        context: Context,
        userLat: Double,
        userLng: Double,
        radiusMeters: Double = 5000.0,
        limit: Int = 30
    ): List<FacilityItem> = withContext(Dispatchers.IO) {
        val all = loadAll(context)
        if (all.isEmpty()) return@withContext emptyList()

        all.mapNotNull { entry ->
            val dist = ShelterService.distanceMeters(userLat, userLng, entry.lat, entry.lng)
            if (dist <= radiusMeters) {
                val extra = buildString {
                    entry.loc?.let { append(it) }
                    entry.cap?.takeIf { it.isNotBlank() && it != "0" }?.let {
                        if (isNotEmpty()) append(" · ")
                        append("수용 ${it}명")
                    }
                    entry.type?.let {
                        if (isNotEmpty()) append(" · ")
                        append(it)
                    }
                }
                FacilityItem(
                    id = "gov_shelter_${"%.5f".format(entry.lat)}_${"%.5f".format(entry.lng)}",
                    name = entry.name,
                    address = entry.addr ?: "",
                    latitude = entry.lat,
                    longitude = entry.lng,
                    category = Constants.FACILITY_SHELTER,
                    extra = extra.ifBlank { "민방위대피시설" }
                ) to dist
            } else null
        }
            .sortedBy { it.second }
            .take(limit)
            .map { it.first }
    }
}
