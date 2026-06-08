package com.barodaepi.app.service

import android.util.Log
import com.barodaepi.app.data.api.RetrofitClient
import com.barodaepi.app.data.model.AiGuide
import com.barodaepi.app.data.model.DisasterMessage
import com.barodaepi.app.util.Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * ★ 핵심 서비스 클래스 (포인트 2)
 *
 *  [흐름]
 *   1) 행안부 재난문자 API 호출 → 최신 재난문자 1건 가져오기
 *   2) 메시지 원문 + 사용자 GPS 좌표 → Gemini 프롬프트 구성
 *   3) Gemini API 응답 → "1)위험요인 2)현재상황 3)즉시행동요령" 3줄로 파싱
 *   4) AiGuide 객체로 반환 (개인화 가이드 포함)
 *
 *  [포인트 1: No Local DB]
 *   - 캐싱하지 않고 매 호출마다 최신 데이터를 서버에서 받아옴.
 *
 *  사용 예 (Activity 또는 ViewModel 에서):
 *    lifecycleScope.launch {
 *        val guide = DisasterService.fetchLatestDisasterGuide(userLat, userLng)
 *        binding.tvRisk.text       = guide.risk
 *        binding.tvSituation.text  = guide.situation
 *        binding.tvAction.text     = guide.action
 *        binding.tvLocation.text   = guide.locationGuide
 *    }
 */
object DisasterService {

    private const val TAG = "DisasterService"

    /**
     * 최신 재난문자 1건 + Gemini 분석 결과 반환.
     * - regionName 이 null 이면 전국 최신.
     * - userLat/userLng 이 null 이면 위치 기반 가이드는 빈 문자열.
     */
    suspend fun fetchLatestDisasterGuide(
        userLat: Double? = null,
        userLng: Double? = null,
        regionName: String? = null
    ): AiGuide = withContext(Dispatchers.IO) {
        try {
            // 1) 최신 재난문자 조회
            val msgResponse = RetrofitClient.disasterMsgApi.getDisasterMessages(
                serviceKey = Constants.PUBLIC_DATA_SERVICE_KEY,
                pageNo = 1,
                numOfRows = 1,
                regionName = regionName
            )

            val latest = msgResponse.body?.firstOrNull()
                ?: return@withContext AiGuide.error("최근 재난문자가 없습니다.")

            Log.d(TAG, "Latest disaster message: ${latest.content}")

            // 2) Gemini 호출
            analyzeWithGemini(latest, userLat, userLng)

        } catch (e: Exception) {
            Log.e(TAG, "fetchLatestDisasterGuide error", e)
            AiGuide.error("네트워크 오류: ${e.message}")
        }
    }

    /**
     * 최근 7일 재난문자 목록 (재난문자 탭에서 사용).
     * - 공공데이터 API 호출 실패 시 샘플 데이터 반환 (오프라인 데모용).
     * - 24시간 이상 지난 메시지는 [DisasterMessage] 의 [extra] 처럼 "지난 알림" 표시.
     */
    suspend fun fetchRecentMessages(numRows: Int = 50, regionName: String? = null): List<DisasterMessage> =
        withContext(Dispatchers.IO) {
            // API 키 미설정 → 샘플 데이터 즉시 반환
            if (Constants.PUBLIC_DATA_SERVICE_KEY == "YOUR_PUBLIC_DATA_KEY") {
                return@withContext sampleMessages()
            }

            val apiResult = try {
                val res = RetrofitClient.disasterMsgApi.getDisasterMessages(
                    serviceKey = Constants.DISASTER_MSG_API_KEY,
                    pageNo = 1,
                    numOfRows = numRows,
                    regionName = regionName
                )
                val all = res.body.orEmpty()
                Log.d(TAG, "재난문자 API 응답: ${all.size}건")
                // 7일 이내만 필터
                val cutoffMillis = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
                all.filter { msg ->
                    val time = parseCreatedAt(msg.createdAt)
                    time == 0L || time >= cutoffMillis
                }
            } catch (e: Exception) {
                Log.e(TAG, "재난문자 API 실패 → 샘플 폴백", e)
                emptyList()
            }

            // ★ 비어 있으면 무조건 샘플 폴백 (이전엔 비어있어도 빈 리스트 그대로 반환했음)
            apiResult.ifEmpty {
                Log.w(TAG, "재난문자 API 결과 0건 → 샘플 5건 표시")
                sampleMessages()
            }
        }

    /** "2026/05/14 10:30:00" 또는 "2026-05-14 10:30:00" → epoch millis */
    private fun parseCreatedAt(s: String?): Long {
        if (s.isNullOrBlank()) return 0L
        val normalized = s.replace("-", "/").trim()
        return try {
            java.text.SimpleDateFormat("yyyy/MM/dd HH:mm:ss", java.util.Locale.KOREA)
                .parse(normalized)?.time ?: 0L
        } catch (_: Exception) { 0L }
    }

    /** API 키 없거나 실패 시 보여줄 샘플 재난문자 */
    private fun sampleMessages(): List<DisasterMessage> {
        val now = System.currentTimeMillis()
        fun toStr(offsetMillis: Long): String {
            val date = java.util.Date(now - offsetMillis)
            return java.text.SimpleDateFormat("yyyy/MM/dd HH:mm:ss", java.util.Locale.KOREA).format(date)
        }
        return listOf(
            DisasterMessage(
                serialNo = "1",
                createdAt = toStr(2 * 60 * 60 * 1000),       // 2시간 전
                content = "[기상청] 오늘 14시까지 서울·경기 지역 호우주의보. 저지대·하천변 출입 자제 바랍니다.",
                region = "서울특별시",
                level = "긴급재난",
                type = "호우"
            ),
            DisasterMessage(
                serialNo = "2",
                createdAt = toStr(10 * 60 * 60 * 1000),      // 10시간 전
                content = "[행정안전부] 폭염주의보 발효. 노약자·어린이 야외활동 자제, 충분한 수분 섭취 바랍니다.",
                region = "전국",
                level = "안전안내",
                type = "폭염"
            ),
            DisasterMessage(
                serialNo = "3",
                createdAt = toStr(28L * 60 * 60 * 1000),     // 28시간 전 (지난 알림)
                content = "[중앙재난안전대책본부] 지진 발생. 진앙 인근 주민은 가스밸브 차단, 책상 밑 대피.",
                region = "경상북도 포항시",
                level = "위급재난",
                type = "지진"
            ),
            DisasterMessage(
                serialNo = "4",
                createdAt = toStr(2L * 24 * 60 * 60 * 1000), // 2일 전
                content = "[산림청] 강원·경북 일대 산불 경보. 입산 통제 구역 확인하시고 화기 사용 자제.",
                region = "강원·경북",
                level = "긴급재난",
                type = "산불"
            ),
            DisasterMessage(
                serialNo = "5",
                createdAt = toStr(5L * 24 * 60 * 60 * 1000), // 5일 전
                content = "[질병관리청] 미세먼지 농도 '나쁨'. 외출 시 마스크 착용, 호흡기 질환자 주의.",
                region = "수도권",
                level = "안전안내",
                type = "미세먼지"
            )
        )
    }

    /**
     * 직접 받은 메시지 원문(예: 푸시로 받은 재난문자)에 대해 즉시 Gemini 분석만 수행.
     */
    suspend fun analyzeMessage(
        rawMessage: String,
        userLat: Double? = null,
        userLng: Double? = null
    ): AiGuide = withContext(Dispatchers.IO) {
        val fakeMessage = DisasterMessage(content = rawMessage, type = "직접입력")
        analyzeWithGemini(fakeMessage, userLat, userLng)
    }

    // -----------------------------------------------------------------
    // Gemini 호출 + 파싱
    // -----------------------------------------------------------------
    private suspend fun analyzeWithGemini(
        msg: DisasterMessage,
        userLat: Double?,
        userLng: Double?
    ): AiGuide {
        return try {
            val prompt = buildPrompt(msg, userLat, userLng)
            // AiChatService 와 동일한 방식으로 Gemini 호출 (모델 폴백 체인)
            val text = AiChatService.callGeminiRaw(prompt)
            Log.d(TAG, "Gemini raw response:\n$text")
            parseGuide(text)
        } catch (e: Exception) {
            Log.e(TAG, "analyzeWithGemini error", e)
            AiGuide.error("AI 분석 오류: ${e.message}")
        }
    }

    /**
     * Gemini 프롬프트 빌더.
     * - 응답 포맷을 고정해 파싱이 깨지지 않도록 함.
     * - 위치 좌표가 있으면 개인화 라인을 추가.
     */
    private fun buildPrompt(
        msg: DisasterMessage,
        userLat: Double?,
        userLng: Double?
    ): String {
        val locationLine = if (userLat != null && userLng != null) {
            "사용자 현재 GPS 좌표: 위도 $userLat, 경도 $userLng"
        } else {
            "사용자 GPS 좌표: 알 수 없음"
        }

        return """
            당신은 한국의 재난 안전 전문 가이드입니다.
            아래 [재난문자]를 분석하고, 사용자에게 즉시 도움이 되도록 짧고 명확하게 응답하세요.

            [재난문자]
            - 종류: ${msg.type ?: "미상"}
            - 지역: ${msg.region ?: "미상"}
            - 원문: ${msg.content ?: "내용 없음"}

            [사용자 정보]
            $locationLine

            [응답 형식] (반드시 아래 4개 라벨을 그대로 사용해 줄바꿈으로 구분)
            위험요인: (한 줄로 핵심 위험 요소)
            현재상황: (한 줄로 상황 요약)
            행동요령: (한 줄로 지금 당장 해야 할 행동)
            위치가이드: (사용자 GPS 좌표를 고려한 한 줄 개인화 안내. 좌표가 없으면 "위치 권한이 필요합니다." 라고 답하세요.)
        """.trimIndent()
    }

    /**
     * Gemini 응답 텍스트 → AiGuide 파싱.
     * 형식이 어긋나면 가능한 만큼만 채워서 반환.
     */
    private fun parseGuide(text: String): AiGuide {
        if (text.isBlank()) return AiGuide.error("AI 응답이 비어 있습니다.")

        fun extract(label: String): String {
            val regex = Regex("$label\\s*[:：]\\s*(.+)")
            return regex.find(text)?.groupValues?.get(1)?.trim().orEmpty()
        }

        return AiGuide(
            risk = extract("위험요인").ifBlank { "정보 없음" },
            situation = extract("현재상황").ifBlank { "정보 없음" },
            action = extract("행동요령").ifBlank { "안전한 장소로 즉시 이동하세요." },
            locationGuide = extract("위치가이드"),
            raw = text
        )
    }
}
