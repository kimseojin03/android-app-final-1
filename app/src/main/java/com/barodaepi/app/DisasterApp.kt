package com.barodaepi.app

import android.app.Application
import android.util.Log
import com.barodaepi.app.util.Constants
import com.kakao.vectormap.KakaoMapSdk

/**
 * 글로벌 Application 클래스.
 * - Kakao Map SDK 초기화.
 */
class DisasterApp : Application() {

    companion object {
        var kakaoSdkInitialized = false
            private set
    }

    override fun onCreate() {
        super.onCreate()
        try {
            Log.d("DisasterApp", "▶ KakaoMapSdk.init 시작 key=${Constants.KAKAO_NATIVE_APP_KEY}")
            Log.d("DisasterApp", "▶ 패키지명: ${packageName}")
            KakaoMapSdk.init(this, Constants.KAKAO_NATIVE_APP_KEY)
            kakaoSdkInitialized = true
            Log.d("DisasterApp", "✅ KakaoMapSdk 초기화 성공")
        } catch (e: Exception) {
            Log.e("DisasterApp", "❌ KakaoMapSdk 초기화 실패: ${e.javaClass.simpleName}: ${e.message}", e)
        }
    }
}
