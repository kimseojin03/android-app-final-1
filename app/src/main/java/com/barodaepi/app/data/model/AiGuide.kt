package com.barodaepi.app.data.model

/**
 * Gemini 가 분석한 결과를 앱에서 사용하기 좋게 파싱한 모델.
 *
 * 포인트 2 (Gemini 3줄 요약) 의 산출물:
 *   1) 위험 요인 (risk)
 *   2) 현재 상황 (situation)
 *   3) 즉시 행동 요령 (action)
 *
 * + 위치 기반 가이드 (locationGuide)
 */
data class AiGuide(
    val risk: String,            // 1줄: 무엇이 위험한가
    val situation: String,       // 1줄: 지금 상황 요약
    val action: String,          // 1줄: 즉시 행동 요령
    val locationGuide: String,   // 사용자 GPS 기반 개인화 가이드 ("강 근처라 OO으로 이동")
    val raw: String              // 가공 전 원문(디버깅/표시용)
) {
    companion object {
        fun empty() = AiGuide("", "", "", "", "")
        fun error(msg: String) = AiGuide(
            risk = "분석 실패",
            situation = msg,
            action = "잠시 후 다시 시도해 주세요.",
            locationGuide = "",
            raw = msg
        )
    }
}
