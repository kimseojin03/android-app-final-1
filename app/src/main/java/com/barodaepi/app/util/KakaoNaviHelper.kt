package com.barodaepi.app.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast

/**
 * 길안내 헬퍼.
 *
 * 동작 순서:
 *  1) 카카오내비 앱 (route URI)
 *  2) 카카오맵 앱 (route URI)
 *  3) 네이버 지도 앱 (route URI)
 *  4) geo: URI → 구글맵 등 어떤 지도 앱이든 목적지 핀 표시 (라우팅 X, 항상 동작)
 *  5) 카카오맵 웹 (브라우저)
 *
 * 4번 폴백으로 인해 "Can't find a way there" 같은 에러가 발생하지 않습니다.
 * (geo: URI 는 목적지 핀만 표시 → 사용자가 지도 앱에서 직접 '경로' 버튼 탭)
 */
object KakaoNaviHelper {

    private const val PKG_KAKAO_NAVI = "com.locnall.KimGiSa"
    private const val PKG_KAKAO_MAP = "net.daum.android.map"
    private const val PKG_NAVER_MAP = "com.nhn.android.nmap"

    fun startNavi(
        context: Context,
        destName: String,
        destLat: Double,
        destLng: Double
    ) {
        val encoded = Uri.encode(destName)

        // 1) 카카오내비 (한국 차량 네비)
        if (isInstalled(context, PKG_KAKAO_NAVI)) {
            val uri = Uri.parse("kakaonavi://navigate?name=$encoded&y=$destLat&x=$destLng&coord_type=wgs84")
            if (tryStart(context, uri)) return
        }

        // 2) 카카오맵
        if (isInstalled(context, PKG_KAKAO_MAP)) {
            val uri = Uri.parse("kakaomap://route?ep=$destLat,$destLng&by=CAR")
            if (tryStart(context, uri)) return
        }

        // 3) 네이버 지도
        if (isInstalled(context, PKG_NAVER_MAP)) {
            val uri = Uri.parse(
                "nmap://route/car?dlat=$destLat&dlng=$destLng&dname=$encoded&appname=com.barodaepi.app"
            )
            if (tryStart(context, uri)) return
        }

        // 4) geo: URI - 어떤 지도 앱이든 핀 표시 (항상 동작)
        val geoUri = Uri.parse("geo:$destLat,$destLng?q=$destLat,$destLng($encoded)")
        if (tryStart(context, geoUri)) return

        // 5) 브라우저 폴백
        openKakaoMapWeb(context, destName, destLat, destLng)
    }

    private fun tryStart(context: Context, uri: Uri): Boolean = try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (_: ActivityNotFoundException) { false } catch (_: Exception) { false }

    private fun openKakaoMapWeb(
        context: Context, destName: String, destLat: Double, destLng: Double
    ) {
        val encoded = Uri.encode(destName)
        val webUri = Uri.parse("https://map.kakao.com/link/to/$encoded,$destLat,$destLng")
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            Toast.makeText(context, "지도 앱을 열 수 없습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun isInstalled(context: Context, pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) { false }
}
