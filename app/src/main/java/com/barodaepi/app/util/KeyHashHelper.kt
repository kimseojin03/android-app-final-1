package com.barodaepi.app.util

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import android.util.Log
import java.security.MessageDigest

/**
 * 카카오 콘솔에 등록해야 할 **앱 키해시** 를 Logcat 에 출력.
 *
 * 사용법:
 *   1. 앱 실행 → Logcat 에서 "KAKAO_KEY_HASH" 검색
 *   2. 출력된 해시(약 28자) 복사
 *   3. https://developers.kakao.com → 내 애플리케이션 → 플랫폼 → Android
 *      "키 해시" 에 붙여넣고 저장
 *   4. 등록 후 약 5~10분 뒤 카카오맵/카카오로그인 정상 동작
 */
object KeyHashHelper {

    private const val TAG = "KAKAO_KEY_HASH"

    @Suppress("DEPRECATION", "PackageManagerGetSignatures")
    fun printKeyHash(context: Context) {
        try {
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                info.signingInfo?.apkContentsSigners
            } else {
                val info = context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNATURES
                )
                info.signatures
            }

            signatures?.forEach { sig ->
                val md = MessageDigest.getInstance("SHA")
                md.update(sig.toByteArray())
                val keyHash = Base64.encodeToString(md.digest(), Base64.NO_WRAP)
                Log.d(TAG, "==========================================")
                Log.d(TAG, "Kakao 콘솔에 등록할 키해시:")
                Log.d(TAG, keyHash)
                Log.d(TAG, "==========================================")
            }
        } catch (e: Exception) {
            Log.e(TAG, "키해시 출력 실패", e)
        }
    }
}
