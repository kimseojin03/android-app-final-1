package com.barodaepi.app.service

import android.util.Log
import com.barodaepi.app.data.api.RetrofitClient
import com.barodaepi.app.data.model.GeminiRequest
import com.barodaepi.app.util.Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 하이브리드 AI 채팅 서비스.
 *
 * 우선순위:
 *  1) 오프라인 지식 베이스 (지진/화재/태풍 등 자주 묻는 재난 질문)
 *  2) Gemini API (오프라인 답변 없는 경우)
 *  3) 폴백 안내 메시지 (네트워크 끊김/키 없음)
 */
object AiChatService {

    private const val TAG = "AiChatService"

    /**
     * 모델 이름 폴백 체인. 첫 번째가 404면 다음 모델로 자동 시도.
     * Google이 모델 라인업을 자주 개편해서, 어느 하나는 작동하도록 여러 개 시도.
     */
    private val MODEL_FALLBACK_CHAIN = listOf(
        "gemini-2.0-flash",         // 2025년 신규 (가장 빠름·저렴)
        "gemini-1.5-flash-latest",  // 자동 최신 1.5 Flash
        "gemini-1.5-flash",         // 구버전 명시
        "gemini-1.5-flash-002",     // 1.5 002 fixed
        "gemini-pro"                // 최후 폴백 (구형)
    )

    /** 첫 호출에 성공한 모델 캐싱 (다음부터는 바로 그 모델 사용) */
    @Volatile
    private var cachedWorkingModel: String? = null

    /** API 키가 새 형식인지 확인 (AQ. 으로 시작하면 x-goog-api-key 헤더 사용) */
    private fun useHeaderAuth(): Boolean = Constants.GEMINI_API_KEY.startsWith("AQ.")

    /** 사용자 키로 사용 가능한 모델 목록 (한 번 조회 후 캐싱) */
    @Volatile
    private var availableModels: List<String>? = null

    /** listModels API 로 사용 가능한 모델 자동 발견 */
    private suspend fun discoverAvailableModels(): List<String>? {
        availableModels?.let { return it }
        return try {
            val res = if (useHeaderAuth()) {
                RetrofitClient.geminiApi.listModelsHeader(Constants.GEMINI_API_KEY)
            } else {
                RetrofitClient.geminiApi.listModels(Constants.GEMINI_API_KEY)
            }
            val names = res.models.orEmpty()
                .filter { it.supportedGenerationMethods?.contains("generateContent") == true }
                .mapNotNull { it.shortName() }
            Log.d(TAG, "✓ 사용 가능 모델 ${names.size}개: ${names.take(10).joinToString()}")
            availableModels = names
            names
        } catch (e: Exception) {
            Log.e(TAG, "모델 목록 조회 실패: ${e.javaClass.simpleName} - ${e.message}", e)
            if (e is retrofit2.HttpException) {
                val errBody = try { e.response()?.errorBody()?.string() } catch (_: Exception) { null }
                Log.e(TAG, "listModels 응답 본문: ${errBody?.take(300)}")
            }
            null
        }
    }

    private suspend fun callGeminiWithFallback(request: GeminiRequest): com.barodaepi.app.data.model.GeminiResponse {
        val discovered = discoverAvailableModels()
        val tryOrder = buildList {
            cachedWorkingModel?.let { add(it) }
            discovered?.let { addAll(it) }
            addAll(MODEL_FALLBACK_CHAIN)
        }.distinct()

        var lastError: Exception? = null
        for (model in tryOrder) {
            for (useV1 in listOf(false, true)) {
                // 재시도 최대 2회 (429, 500 등 일시 오류 대비)
                for (retry in 0..1) {
                    try {
                        val version = if (useV1) "v1" else "v1beta"
                        if (retry == 0) Log.d(TAG, "→ Gemini 시도: $version / $model")
                        else Log.d(TAG, "→ 재시도 $retry: $version / $model")

                        val res = if (useHeaderAuth()) {
                            if (useV1) {
                                RetrofitClient.geminiApi.generateContentV1Header(
                                    model = model,
                                    apiKey = Constants.GEMINI_API_KEY,
                                    request = request
                                )
                            } else {
                                RetrofitClient.geminiApi.generateContentHeader(
                                    model = model,
                                    apiKey = Constants.GEMINI_API_KEY,
                                    request = request
                                )
                            }
                        } else {
                            if (useV1) {
                                RetrofitClient.geminiApi.generateContentV1(
                                    model = model,
                                    apiKey = Constants.GEMINI_API_KEY,
                                    request = request
                                )
                            } else {
                                RetrofitClient.geminiApi.generateContent(
                                    model = model,
                                    apiKey = Constants.GEMINI_API_KEY,
                                    request = request
                                )
                            }
                        }
                        cachedWorkingModel = model
                        Log.d(TAG, "✅ 성공: $version / $model")
                        return res
                    } catch (e: retrofit2.HttpException) {
                        val errBody = try { e.response()?.errorBody()?.string() } catch (_: Exception) { null }
                        Log.w(TAG, "✗ HTTP ${e.code()} / model=$model / v1=$useV1 / body=${errBody?.take(200)}")
                        lastError = e

                        when (e.code()) {
                            404 -> break // 모델 없음 → 다음 모델로
                            429, 500, 502, 503 -> {
                                // 일시 오류 → 2초 대기 후 재시도
                                if (retry < 1) {
                                    Log.d(TAG, "⏳ ${e.code()} 일시 오류, 2초 후 재시도...")
                                    kotlinx.coroutines.delay(2000)
                                    continue
                                }
                                // 재시도도 실패 → 다음 모델로
                                break
                            }
                            400 -> throw RuntimeException("요청 형식 오류 | ${errBody?.take(150)}")
                            403 -> throw RuntimeException("API 키 권한 없음 (Generative Language API 활성화 필요)")
                            else -> break // 기타 에러 → 다음 모델로
                        }
                    } catch (e: java.net.SocketTimeoutException) {
                        Log.w(TAG, "✗ 타임아웃 / model=$model / v1=$useV1")
                        lastError = e
                        if (retry < 1) {
                            kotlinx.coroutines.delay(1000)
                            continue
                        }
                        break
                    } catch (e: java.io.IOException) {
                        Log.w(TAG, "✗ 네트워크 오류: ${e.message}")
                        lastError = e
                        break // 네트워크 끊김 → 더 시도해봐야 의미 없음
                    }
                }
            }
        }

        val available = discovered?.joinToString() ?: "(목록 조회도 실패)"
        throw RuntimeException("모든 모델/path 404. 사용 가능 모델: $available")
    }

    /**
     * 단순 프롬프트 → Gemini 텍스트 응답 (폴백 체인 포함).
     * DisasterService 등 외부에서도 동일한 폴백 체인을 재사용하도록 공개.
     */
    suspend fun callGeminiRaw(prompt: String): String = withContext(Dispatchers.IO) {
        val res = callGeminiWithFallback(GeminiRequest.ofText(prompt))
        res.text().trim()
    }

    suspend fun ask(userQuestion: String, userLat: Double? = null, userLng: Double? = null): String =
        withContext(Dispatchers.IO) {
            // 1) 오프라인 답변 우선 시도
            OfflineKnowledge.findAnswer(userQuestion)?.let { return@withContext it }

            // 2) API 키 미설정 시 폴백 메시지
            if (Constants.GEMINI_API_KEY == "YOUR_GEMINI_API_KEY") {
                return@withContext """
                    🔌 AI 답변 (오프라인 모드)

                    "${userQuestion}" 에 대한 정확한 답변이 준비되지 않았습니다.
                    인터넷 연결 + Gemini API 키 설정 후 더 정밀한 답변을 받을 수 있습니다.

                    💡 지금 시도해 보세요:
                    • "지진 났을 때 어떻게 해?"
                    • "화재 시 행동요령"
                    • "태풍 대비 준비물"
                    • "비상가방 챙길 것"
                """.trimIndent()
            }

            // 3) Gemini 호출
            try {
                val locationLine = if (userLat != null && userLng != null) {
                    "사용자 GPS: 위도 $userLat, 경도 $userLng"
                } else "위치 정보 없음"

                val prompt = """
                    당신은 한국의 재난 안전 가이드 AI "바로대피"입니다.
                    주 역할은 재난·안전 정보 안내이지만, **사용자가 일상 대화나 잡담을 걸어오면 친근하게 받아주세요.**

                    [응답 원칙]
                    - 한국어로, 친근하고 따뜻한 말투로 (반말 X, "~요" 체)
                    - 재난·안전 질문은 행정안전부 공식 가이드 기반으로 5단계 행동요령처럼 구체적으로
                    - 일상 대화·인사·잡담은 자연스럽게 (단답형 X, 풍성하게)
                    - 가능하면 사용자 위치·계절·시간을 활용한 개인화 정보 포함
                    - 의학·법률 단정 금지, 위험 행동은 119/112 등 공식 채널 안내
                    - 분량: **6~10줄 정도, 줄바꿈으로 읽기 좋게**. 단답 금지.
                    - 너무 짧으면 "더 궁금한 점 있으세요?" 같은 후속 안내 추가

                    [참고]
                    $locationLine
                    오늘 날짜: ${java.text.SimpleDateFormat("yyyy년 M월 d일", java.util.Locale.KOREA).format(java.util.Date())}

                    [사용자 질문]
                    $userQuestion
                """.trimIndent()

                val res = callGeminiWithFallback(GeminiRequest.ofText(prompt))
                res.text().trim().ifBlank {
                    "AI 응답을 받지 못했습니다. 잠시 후 다시 시도해 주세요."
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gemini ask error: ${e.javaClass.simpleName} - ${e.message}", e)
                val errType = e.javaClass.simpleName
                val errMsg = e.message?.take(100) ?: "알 수 없음"
                """📡 AI 호출 실패
                  |
                  |[$errType] $errMsg
                  |
                  |해결 방법:
                  |1) 휴대폰 Wi-Fi/데이터 연결 확인
                  |2) Gemini API 키 유효한지 확인
                  |3) Logcat 에서 'AiChatService' 검색
                  |
                  |오프라인 답변은 빠른 질문 칩을 눌러주세요.""".trimMargin()
            }
        }

    /**
     * 헤더 배너 메시지.
     * - API 키 없거나 호출 실패 → 오프라인 계절 가이드.
     * - 정상이면 Gemini 가 생성한 위치 기반 한 줄.
     */
    suspend fun fetchPreparationBanner(userLat: Double?, userLng: Double?): String =
        withContext(Dispatchers.IO) {
            // API 키 없으면 즉시 오프라인 가이드
            if (Constants.GEMINI_API_KEY == "YOUR_GEMINI_API_KEY") {
                return@withContext OfflineKnowledge.defaultPreparationBanner()
            }

            try {
                val locationLine = if (userLat != null && userLng != null) {
                    "사용자 GPS: 위도 $userLat, 경도 $userLng"
                } else "위치 정보 없음 (서울 기준)"

                val prompt = """
                    오늘 한국에서 발생 가능성이 높은 재난 1개를 가정하고,
                    아래 형식으로 한 줄 안내문을 작성하세요. 한국어, 50자 이내.

                    형식: "현재 [지역/계절] [위험] 위험이 있으니 [물품A], [물품B], [물품C] 등을 챙겨주세요."

                    $locationLine

                    응답은 본문 한 줄만, 따옴표 빼고.
                """.trimIndent()

                val res = callGeminiWithFallback(GeminiRequest.ofText(prompt))
                res.text().trim().ifBlank { OfflineKnowledge.defaultPreparationBanner() }
            } catch (e: Exception) {
                Log.e(TAG, "fetchPreparationBanner error", e)
                OfflineKnowledge.defaultPreparationBanner()
            }
        }
}
