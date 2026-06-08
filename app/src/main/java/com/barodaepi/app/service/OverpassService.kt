package com.barodaepi.app.service

/**
 * [비활성] OpenStreetMap Overpass API — 카카오 로컬 API로 대체됨.
 *
 * 이전: OSM Overpass로 시설 데이터를 조회했으나,
 *  - 한국 시설 데이터가 불완전하고 이름이 부정확한 경우가 많음
 *  - 카카오 로컬 API가 한국 POI 데이터를 훨씬 정확하게 제공
 *
 * 현재: ShelterService가 카카오 로컬 API + StaticFacilitiesService를 사용.
 */
@Deprecated("카카오 로컬 API로 대체됨")
object OverpassService
