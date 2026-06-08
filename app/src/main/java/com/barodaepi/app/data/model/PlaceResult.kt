package com.barodaepi.app.data.model

/** UI 에서 쓰는 단순화된 검색 결과 */
data class PlaceResult(
    val name: String,
    val fullAddress: String,
    val latitude: Double,
    val longitude: Double
)
