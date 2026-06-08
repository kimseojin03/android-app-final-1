package com.barodaepi.app.data.model

import com.google.gson.annotations.SerializedName

/**
 * 카카오 로컬 API 검색 응답.
 * 키워드 검색, 카테고리 검색 모두 동일한 응답 구조.
 */
data class KakaoSearchResponse(
    @SerializedName("meta") val meta: KakaoMeta?,
    @SerializedName("documents") val documents: List<KakaoPlace>?
)

data class KakaoMeta(
    @SerializedName("total_count") val totalCount: Int?,
    @SerializedName("pageable_count") val pageableCount: Int?,
    @SerializedName("is_end") val isEnd: Boolean?,
    @SerializedName("same_name") val sameName: SameName?
)

data class SameName(
    @SerializedName("region") val region: List<String>?,
    @SerializedName("keyword") val keyword: String?,
    @SerializedName("selected_region") val selectedRegion: String?
)

/**
 * 카카오 장소 데이터.
 * 실제 한국 POI 데이터 — 정확한 이름, 주소, 좌표, 전화번호 포함.
 */
data class KakaoPlace(
    @SerializedName("id") val id: String?,
    @SerializedName("place_name") val placeName: String?,
    @SerializedName("category_name") val categoryName: String?,
    @SerializedName("category_group_code") val categoryGroupCode: String?,
    @SerializedName("category_group_name") val categoryGroupName: String?,
    @SerializedName("phone") val phone: String?,
    @SerializedName("address_name") val addressName: String?,
    @SerializedName("road_address_name") val roadAddressName: String?,
    @SerializedName("x") val x: String?,  // 경도 (longitude)
    @SerializedName("y") val y: String?,  // 위도 (latitude)
    @SerializedName("place_url") val placeUrl: String?,
    @SerializedName("distance") val distance: String?  // 미터 단위 (검색 좌표 기준)
)
