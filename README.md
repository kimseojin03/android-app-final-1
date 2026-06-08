# 바로대피 (BaroDaepi)

재난 상황에서 가장 가까운 대피소와 응급시설을 빠르게 찾아주는 Android 앱입니다.

## 데모 영상

[![바로대피 데모](https://img.youtube.com/vi/oKX7iOWoSAA/0.jpg)](https://youtu.be/oKX7iOWoSAA)

> [https://youtu.be/oKX7iOWoSAA](https://youtu.be/oKX7iOWoSAA)

## 주요 기능

- **실시간 주변시설 검색** — 대피소, 응급실, 병원, 경찰서, 소방서를 카카오맵 위에 표시
- **정부 지정 대피소 17,210곳** — 공공데이터포털 민방위대피시설 데이터 탑재
- **GPS 7단계 위치 탐색** — Fused Location → GPS → Network 순차 시도로 빠른 위치 확보
- **오프라인 모드** — 인터넷 없이도 대피소 조회, 응급 행동요령, 지도 타일 캐시 지원
- **AI 재난 상담** — Google Gemini API 기반 재난 대응 챗봇
- **긴급 연락** — 119, 112, 1339 원터치 전화 + 카카오내비 길안내
- **SOS 기능** — 긴급 상황 시 위치 공유

## 기술 스택

| 구분 | 기술 |
|------|------|
| 플랫폼 | Android (Kotlin) |
| 지도 | Kakao Map SDK v2 |
| 시설 검색 | Kakao Local REST API |
| 대피소 데이터 | 공공데이터포털 민방위대피시설 CSV (17,210건) |
| AI 챗봇 | Google Gemini API (gemini-2.0-flash) |
| 네트워크 | Retrofit2 + Gson |
| 비동기 처리 | Kotlin Coroutines |

## 실행 방법

1. Android Studio에서 프로젝트 열기
2. `app/src/main/java/com/barodaepi/app/util/Constants.kt`에 본인의 API 키 입력
3. 실제 기기(ARM) 연결 후 Run (카카오맵 SDK는 에뮬레이터 x86 미지원)

### 필요한 API 키

| API | 발급처 | 비고 |
|-----|--------|------|
| Gemini API Key | [Google AI Studio](https://aistudio.google.com/apikey) | AI 챗봇용 |
| Kakao Native App Key | [Kakao Developers](https://developers.kakao.com) | 지도 SDK용 |
| Kakao REST API Key | [Kakao Developers](https://developers.kakao.com) | 시설 검색용 |
| 공공데이터 Service Key | [data.go.kr](https://data.go.kr) | 대피소 API용 |

## 필요 권한

- 위치 권한 (ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)
- 인터넷 (INTERNET, ACCESS_NETWORK_STATE)

## 개발자

- 김서진 (평택대학교)
