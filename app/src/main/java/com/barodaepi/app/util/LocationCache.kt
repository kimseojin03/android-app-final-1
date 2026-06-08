package com.barodaepi.app.util

import android.content.Context

/**
 * 마지막으로 잡힌 GPS 좌표를 SharedPreferences 에 저장.
 *
 * 개선:
 *  - "사용자가 직접 설정했는지" 플래그 추가 (userConfirmed)
 *  - 첫 실행 시 또는 GPS 실패 시 → 도시 선택 다이얼로그 표시 판단에 사용
 */
object LocationCache {

    private const val PREFS_NAME = "barodaepi_loc"
    private const val KEY_LAT = "last_lat"
    private const val KEY_LNG = "last_lng"
    private const val KEY_TIME = "last_time"
    private const val KEY_USER_CONFIRMED = "user_confirmed"

    /**
     * 위치 저장.
     * @param userConfirmed true = 사용자가 도시 선택 또는 GPS로 확인된 위치
     */
    fun save(context: Context, lat: Double, lng: Double, userConfirmed: Boolean = false) {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        p.edit()
            .putString(KEY_LAT, lat.toString())
            .putString(KEY_LNG, lng.toString())
            .putLong(KEY_TIME, System.currentTimeMillis())
            .putBoolean(KEY_USER_CONFIRMED, userConfirmed)
            .apply()
    }

    /** Pair(lat, lng) or null */
    fun load(context: Context): Pair<Double, Double>? {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lat = p.getString(KEY_LAT, null)?.toDoubleOrNull() ?: return null
        val lng = p.getString(KEY_LNG, null)?.toDoubleOrNull() ?: return null
        return lat to lng
    }

    /** 사용자가 직접 확인/선택한 위치인지 */
    fun isUserConfirmed(context: Context): Boolean {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return p.getBoolean(KEY_USER_CONFIRMED, false)
    }

    fun loadTimestamp(context: Context): Long =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getLong(KEY_TIME, 0L)

    /** 캐시 초기화 (디버깅용) */
    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().apply()
    }
}
