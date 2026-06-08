package com.barodaepi.app.data.api

import com.barodaepi.app.data.model.DisasterMsgResponse
import com.barodaepi.app.data.model.EmergencyDto
import com.barodaepi.app.data.model.PoliceDto
import com.barodaepi.app.data.model.PublicDataResponse
import com.barodaepi.app.data.model.ShelterDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * 공공데이터포털 통합 API 인터페이스.
 *
 * 주의:
 *  - serviceKey 는 encoded=true 로 전달 (이미 URL 인코딩된 키가 이중 인코딩되는 것 방지)
 *  - 반환 타입을 Response<T> 래핑 → HTTP 상태코드와 에러 바디 확인 가능
 */
interface PublicDataApiService {

    /**
     * 행안부 재난문자방송 정보 (safetydata.go.kr 신규 엔드포인트 기준)
     * https://www.safetydata.go.kr/V2/api/DSSP-IF-00247
     */
    @GET("V2/api/DSSP-IF-00247")
    suspend fun getDisasterMessages(
        @Query("serviceKey", encoded = true) serviceKey: String,
        @Query("returnType") returnType: String = "json",
        @Query("pageNo") pageNo: Int = 1,
        @Query("numOfRows") numOfRows: Int = 20,
        @Query("crtDt") createdDate: String? = null,
        @Query("rgnNm") regionName: String? = null
    ): DisasterMsgResponse

    /**
     * 행안부_민방위 대피소 (지진옥외대피장소 포함)
     * https://www.data.go.kr/data/15049440/standard.do
     *
     * 주의: 엔드포인트가 바뀔 수 있으므로 HTTP 오류 시 로그 확인
     */
    @GET("1741000/EmergencyAssemblyArea/getArea1List")
    suspend fun getShelters(
        @Query("serviceKey", encoded = true) serviceKey: String,
        @Query("type") type: String = "json",
        @Query("pageNo") pageNo: Int = 1,
        @Query("numOfRows") numOfRows: Int = 100
    ): Response<PublicDataResponse<ShelterDto>>

    /**
     * 행안부_지진해일 대피소 (해안가용 — 보조 소스)
     */
    @GET("1741000/TsunamiShelter/getTsunamiShelter")
    suspend fun getTsunamiShelters(
        @Query("serviceKey", encoded = true) serviceKey: String,
        @Query("type") type: String = "json",
        @Query("pageNo") pageNo: Int = 1,
        @Query("numOfRows") numOfRows: Int = 50
    ): Response<PublicDataResponse<ShelterDto>>

    /**
     * 보건복지부_전국 응급의료기관 정보
     */
    @GET("B552657/ErmctInfoInqireService/getEgytLcinfoInqire")
    suspend fun getEmergencyHospitals(
        @Query("serviceKey", encoded = true) serviceKey: String,
        @Query("_type") type: String = "json",
        @Query("WGS84_LON") lng: Double,
        @Query("WGS84_LAT") lat: Double,
        @Query("pageNo") pageNo: Int = 1,
        @Query("numOfRows") numOfRows: Int = 30
    ): Response<PublicDataResponse<EmergencyDto>>

    /**
     * 경찰청_지구대파출소 위치정보
     */
    @GET("1320000/PolOfficeInfoService/getPolOfficeInfo")
    suspend fun getPoliceStations(
        @Query("serviceKey", encoded = true) serviceKey: String,
        @Query("type") type: String = "json",
        @Query("pageNo") pageNo: Int = 1,
        @Query("numOfRows") numOfRows: Int = 30
    ): Response<PublicDataResponse<PoliceDto>>
}
