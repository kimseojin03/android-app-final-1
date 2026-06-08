package com.barodaepi.app.util

/**
 * 앱 전역 상수 (API 키, URL).
 *
 * ⚠ 보안 주의: 실제 API 키는 본인의 키로 교체해서 사용하세요.
 *   GitHub에 실제 키를 올리면 자동 차단될 수 있습니다.
 */
object Constants {

    // =============================================
    // 1) Google Gemini
    // =============================================
    const val GEMINI_API_KEY = "YOUR_GEMINI_API_KEY"   // ← Google AI Studio에서 발급
    const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/"
    const val GEMINI_MODEL = "gemini-1.5-flash"

    // =============================================
    // 2) 공공데이터포털 (카테고리별 키 분리)
    // =============================================
    /**
     * 공공데이터포털 통합 서비스 키.
     * data.go.kr 에서 각 API 활용 신청 후 발급받은 키를 입력하세요.
     * 같은 키로 여러 API를 사용할 수 있습니다.
     */
    const val PUBLIC_DATA_SERVICE_KEY = "YOUR_PUBLIC_DATA_SERVICE_KEY"   // ← data.go.kr에서 발급

    /** 경찰청_지구대파출소 — 공공데이터포털에서 활용 신청 필요 */
    const val POLICE_API_KEY = PUBLIC_DATA_SERVICE_KEY

    /** 민방위 대피소 */
    const val SHELTER_API_KEY = PUBLIC_DATA_SERVICE_KEY

    /** 보건복지부_전국 응급의료기관 */
    const val EMERGENCY_API_KEY = PUBLIC_DATA_SERVICE_KEY

    /** 행정안전부_재난문자방송 */
    const val DISASTER_MSG_API_KEY = PUBLIC_DATA_SERVICE_KEY

    const val PUBLIC_DATA_BASE_URL = "https://apis.data.go.kr/"
    const val DISASTER_MSG_BASE_URL = "https://www.safetydata.go.kr/"

    // =============================================
    // 3) 카카오
    // - Kakao Developers 콘솔에 keystore 키해시 등록 필요!
    // - https://developers.kakao.com → 내 애플리케이션 → 앱 키
    // =============================================
    /** 네이티브 앱 키 (지도 SDK 초기화에 사용) */
    const val KAKAO_NATIVE_APP_KEY = "YOUR_KAKAO_NATIVE_APP_KEY"   // ← Kakao Developers에서 발급

    /** REST API 키 (카카오 로컬 API 검색에 사용)
     *  ★ Kakao Developers 콘솔 → 내 애플리케이션 → 앱 키 → REST API 키를 입력하세요 ★ */
    const val KAKAO_REST_API_KEY = "YOUR_KAKAO_REST_API_KEY"   // ← Kakao Developers에서 발급

    // =============================================
    // 4) 시설 분류 코드 (앱 내부 식별자)
    // =============================================
    const val FACILITY_POLICE = "POLICE"
    const val FACILITY_EMERGENCY = "EMERGENCY"   // 응급실/응급의료센터 (빨강)
    const val FACILITY_HOSPITAL = "HOSPITAL"     // 일반 병원 (주황)
    const val FACILITY_FIRE = "FIRE"
    const val FACILITY_SHELTER = "SHELTER"
}
