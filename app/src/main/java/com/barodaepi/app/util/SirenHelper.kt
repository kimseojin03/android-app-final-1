package com.barodaepi.app.util

import android.content.Context
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager

/**
 * 휴대폰을 사이렌·호각처럼 사용.
 *
 * - 알람음을 최대 볼륨으로 재생.
 * - 재난 상황에서 위치 알림, 구조 요청용.
 */
object SirenHelper {

    private var ringtone: Ringtone? = null
    private var savedVolume: Int = -1

    fun start(context: Context) {
        try {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (savedVolume == -1) {
                savedVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM)
            }
            // 볼륨 최대
            audio.setStreamVolume(
                AudioManager.STREAM_ALARM,
                audio.getStreamMaxVolume(AudioManager.STREAM_ALARM),
                0
            )
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ringtone = RingtoneManager.getRingtone(context, uri)?.apply {
                isLooping = true
                play()
            }
        } catch (_: Exception) { }
    }

    fun stop(context: Context) {
        try {
            ringtone?.stop()
            ringtone = null
            // 볼륨 복원
            if (savedVolume >= 0) {
                val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audio.setStreamVolume(AudioManager.STREAM_ALARM, savedVolume, 0)
                savedVolume = -1
            }
        } catch (_: Exception) { }
    }

    fun isPlaying(): Boolean = ringtone?.isPlaying == true
}
