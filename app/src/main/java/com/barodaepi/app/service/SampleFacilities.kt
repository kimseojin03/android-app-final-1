package com.barodaepi.app.service

/**
 * [삭제됨] 이전에 API 실패 시 가짜 시설을 랜덤 좌표로 생성하던 코드.
 *
 * 문제점:
 *  - 임의 좌표 → 길안내 시 엉뚱한 장소로 안내
 *  - 실제 시설이 아닌 "인근 응급의료센터" 같은 가짜 이름
 *
 * 대체:
 *  - assets/korea_facilities.json (실제 시설 + 실제 좌표)
 *  - OSM Overpass API (전 세계 실시간 시설)
 *  - 공공데이터포털 API (한국 공식 데이터)
 *
 * 이 파일은 더 이상 사용되지 않습니다.
 */
@Deprecated("가짜 시설 데이터 생성 제거됨. StaticFacilitiesService + OverpassService 사용.")
object SampleFacilities
