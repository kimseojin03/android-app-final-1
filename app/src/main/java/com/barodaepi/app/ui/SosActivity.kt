package com.barodaepi.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.barodaepi.app.databinding.ActivitySosBinding
import com.barodaepi.app.service.LocationService
import com.barodaepi.app.util.LocationCache
import kotlinx.coroutines.launch

/**
 * ★ 차별점: SOS 풀스크린 긴급 모드
 *
 *  - 큰 빨간 화면 + 거대한 SOS 버튼
 *  - 버튼 누르면 3초 카운트다운
 *  - 카운트다운 끝나면 119 자동 다이얼
 *  - 위치 공유: 가족에게 SMS 로 좌표 전송
 *  - 화면 항상 켜짐 (재난 상황 대응)
 */
class SosActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySosBinding
    private val handler = Handler(Looper.getMainLooper())
    private var countdownRunnable: Runnable? = null
    private var userLat: Double? = null
    private var userLng: Double? = null
    private var counting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySosBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 화면 항상 켜짐 (응급 상황)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // 현재 위치 표시 (현재 GPS → 실패 시 캐시)
        binding.tvLocation.text = "위치 확인 중..."
        lifecycleScope.launch {
            val live = LocationService.getCurrentLocation(this@SosActivity)
            if (live != null) {
                userLat = live.latitude
                userLng = live.longitude
            } else {
                LocationCache.load(this@SosActivity)?.let { (lat, lng) ->
                    userLat = lat
                    userLng = lng
                }
            }
            val lat = userLat
            val lng = userLng
            binding.tvLocation.text = if (lat != null && lng != null) {
                "위도 ${"%.4f".format(lat)}, 경도 ${"%.4f".format(lng)}"
            } else "위치 확인 어려움"
        }

        binding.btnSosCard.setOnClickListener { startCountdown() }

        binding.btnCancel.setOnClickListener {
            if (counting) {
                cancelCountdown()
            } else {
                finish()
            }
        }

        binding.btnShareLocation.setOnClickListener { shareLocationViaSms() }
    }

    private fun startCountdown() {
        if (counting) return
        counting = true
        binding.btnSosCard.visibility = View.GONE
        binding.tvCountdown.visibility = View.VISIBLE
        binding.btnCancel.text = "취소 (다이얼 안 함)"

        var remaining = 3
        binding.tvCountdown.text = remaining.toString()

        countdownRunnable = object : Runnable {
            override fun run() {
                remaining--
                if (remaining > 0) {
                    binding.tvCountdown.text = remaining.toString()
                    handler.postDelayed(this, 1000L)
                } else {
                    binding.tvCountdown.text = "🚨"
                    handler.postDelayed({
                        dial119()
                        finish()
                    }, 500L)
                }
            }
        }
        handler.postDelayed(countdownRunnable!!, 1000L)
    }

    private fun cancelCountdown() {
        counting = false
        countdownRunnable?.let { handler.removeCallbacks(it) }
        binding.btnSosCard.visibility = View.VISIBLE
        binding.tvCountdown.visibility = View.GONE
        binding.btnCancel.text = "취소"
    }

    private fun dial119() {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:119")))
        } catch (_: Exception) { }
    }

    private fun shareLocationViaSms() {
        val lat = userLat
        val lng = userLng
        val locText = if (lat != null && lng != null) {
            "긴급 도움 요청. 제 위치: https://maps.google.com/?q=$lat,$lng (위도 $lat, 경도 $lng)"
        } else {
            "긴급 도움 요청. 위치 정보 확인 어려움."
        }

        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("smsto:")
                putExtra("sms_body", locText)
            }
            startActivity(intent)
        } catch (_: Exception) {
            try {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, locText)
                }
                startActivity(Intent.createChooser(intent, "위치 공유"))
            } catch (_: Exception) { }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        countdownRunnable?.let { handler.removeCallbacks(it) }
    }
}
