package com.barodaepi.app.data.model

import com.google.gson.annotations.SerializedName

/**
 * 행정안전부 재난문자방송 API 응답 DTO
 *
 * 공공데이터포털 / safetydata.go.kr 공통 응답 포맷.
 * 응답 키 이름이 한글일 수 있어 SerializedName 으로 매핑.
 */
data class DisasterMsgResponse(
    @SerializedName("header") val header: Header?,
    @SerializedName("body") val body: List<DisasterMessage>?,
    @SerializedName("totalCount") val totalCount: Int? = 0
) {
    data class Header(
        @SerializedName("resultCode") val resultCode: String?,
        @SerializedName("resultMsg") val resultMsg: String?,
        @SerializedName("errorMsg") val errorMsg: String? = null
    )
}

data class DisasterMessage(
    @SerializedName("SN") val serialNo: String? = null,         // 일련번호
    @SerializedName("CRT_DT") val createdAt: String? = null,    // 생성일시 (yyyy/MM/dd HH:mm:ss)
    @SerializedName("MSG_CN") val content: String? = null,      // 메시지 원문
    @SerializedName("RCPTN_RGN_NM") val region: String? = null, // 수신지역명
    @SerializedName("EMRG_STEP_NM") val level: String? = null,  // 긴급단계 (위급/긴급/안전)
    @SerializedName("DST_SE_NM") val type: String? = null,      // 재해구분명 (호우, 지진, 산불 등)
    @SerializedName("REG_YMD") val regYmd: String? = null
)
