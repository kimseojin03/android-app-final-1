package com.barodaepi.app.data.model

import com.google.gson.annotations.SerializedName

/**
 * 시설(대피소/응급실/경찰서/소방서) 공통 모델
 * 4가지 핵심 버튼이 같은 형태로 지도에 마커 찍을 수 있도록 통합.
 */
data class FacilityItem(
    val id: String,         // 시설 고유 ID
    val name: String,       // 시설명
    val address: String,    // 도로명/지번
    val latitude: Double,   // 위도
    val longitude: Double,  // 경도
    val tel: String? = null,// 전화번호
    val category: String,   // POLICE/EMERGENCY/FIRE/SHELTER
    val extra: String? = null // 시설 부가정보 (수용인원, 진료과목 등)
)

// =====================================================================
// 공공데이터 응답 (대피소 표준데이터, 응급실, 경찰서 등은 모두 비슷한 구조)
// =====================================================================

data class PublicDataResponse<T>(
    @SerializedName("response") val response: ResponseBody<T>?
) {
    data class ResponseBody<T>(
        @SerializedName("header") val header: Header?,
        @SerializedName("body") val body: Body<T>?
    )

    data class Header(
        @SerializedName("resultCode") val resultCode: String?,
        @SerializedName("resultMsg") val resultMsg: String?
    )

    data class Body<T>(
        @SerializedName("items") val items: Items<T>?,
        @SerializedName("totalCount") val totalCount: Int?,
        @SerializedName("pageNo") val pageNo: Int?,
        @SerializedName("numOfRows") val numOfRows: Int?
    )

    data class Items<T>(
        @SerializedName("item") val item: List<T>?
    )
}

/**
 * 대피소 표준데이터 (행안부).
 * 필드명은 API마다 달라질 수 있어 여러 매핑을 시도합니다.
 * - 민방위 대피소: arNm, rnaddrJibun, lat, lot
 * - 지진옥외대피장소: vt_acmdfclty_nm, dtl_adres, xcord, ycord
 * - 지진해일대피소: REARE_NM, RONA_DADDR, LAT, LOT
 */
data class ShelterDto(
    // 민방위 대피소
    @SerializedName("arNm") val name1: String? = null,
    @SerializedName("rnaddrJibun") val roadAddr1: String? = null,
    @SerializedName("rdnmadr") val roadAddr2: String? = null,

    // 지진옥외대피장소
    @SerializedName("vt_acmdfclty_nm") val name2: String? = null,
    @SerializedName("dtl_adres") val addr2: String? = null,
    @SerializedName("xcord") val xcoord: Double? = null,
    @SerializedName("ycord") val ycoord: Double? = null,

    // 지진해일/기존
    @SerializedName("REARE_NM") val name3: String? = null,
    @SerializedName("RONA_DADDR") val roadAddr3: String? = null,
    @SerializedName("LOT_DADDR") val lotAddr: String? = null,

    // 공통 좌표 (여러 필드명)
    @SerializedName("LAT") val lat1: Double? = null,
    @SerializedName("LOT") val lng1: Double? = null,
    @SerializedName("lat") val lat2: Double? = null,
    @SerializedName("lot") val lng2: Double? = null,

    @SerializedName("SHLT_SE_NM") val typeName: String? = null,
    @SerializedName("SHNT_PSBLTY_NOPE") val capacity: Int? = null,
    @SerializedName("shlt_se_nm") val typeName2: String? = null,
    @SerializedName("se_nm") val typeName3: String? = null
) {
    /** 여러 필드 중 첫 번째 유효값 반환 */
    val name: String? get() = name1 ?: name2 ?: name3
    val roadAddr: String? get() = roadAddr1 ?: roadAddr2 ?: roadAddr3 ?: addr2 ?: lotAddr
    val lat: Double? get() = lat1 ?: lat2 ?: ycoord
    val lng: Double? get() = lng1 ?: lng2 ?: xcoord
}

/** 응급실 정보 */
data class EmergencyDto(
    @SerializedName("dutyName") val name: String? = null,
    @SerializedName("dutyAddr") val addr: String? = null,
    @SerializedName("dutyTel1") val tel: String? = null,
    @SerializedName("wgs84Lat") val lat: Double? = null,
    @SerializedName("wgs84Lon") val lng: Double? = null,
    @SerializedName("dutyEmcls") val emergencyClass: String? = null
)

/** 경찰관서 정보 */
data class PoliceDto(
    @SerializedName("ORG_NM") val name: String? = null,
    @SerializedName("ADDR") val addr: String? = null,
    @SerializedName("TEL_NO") val tel: String? = null,
    @SerializedName("LAT") val lat: Double? = null,
    @SerializedName("LOT") val lng: Double? = null
)
