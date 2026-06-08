package com.barodaepi.app

import android.Manifest
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.barodaepi.app.databinding.ActivityMainBinding
import com.barodaepi.app.ui.AiChatFragment
import com.barodaepi.app.ui.MapFragment
import com.barodaepi.app.ui.MessagesFragment
import com.barodaepi.app.ui.SafetyFragment
import com.barodaepi.app.util.KeyHashHelper

/**
 * 메인 액티비티 — BottomNavigationView 호스트 (4탭).
 *  - 지도 / AI / 안전 / 문자
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val mapFragment by lazy { MapFragment() }
    private val aiFragment by lazy { AiChatFragment() }
    private val safetyFragment by lazy { SafetyFragment() }
    private val messagesFragment by lazy { MessagesFragment() }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        try {
            val granted = results.values.any { it }
            if (granted) {
                val current = supportFragmentManager.findFragmentById(R.id.fragmentContainer)
                if (current is MapFragment) {
                    current.onLocationPermissionGranted()
                }
            }
        } catch (e: Throwable) {
            android.util.Log.e("MainActivity", "권한 콜백 크래시", e)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            binding = ActivityMainBinding.inflate(layoutInflater)
            setContentView(binding.root)
        } catch (e: Throwable) {
            android.util.Log.e("MainActivity", "❌ 레이아웃 inflate 크래시", e)
            finish()
            return
        }

        // 카카오 콘솔 등록용 키해시 출력 (Logcat: KAKAO_KEY_HASH)
        try { KeyHashHelper.printKeyHash(this) } catch (_: Throwable) { }

        try {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } catch (_: Throwable) { }

        if (savedInstanceState == null) {
            showFragment(mapFragment)
        }

        binding.bottomNav.setOnItemSelectedListener { menu ->
            val fragment: Fragment = when (menu.itemId) {
                R.id.nav_map -> mapFragment
                R.id.nav_ai -> aiFragment
                R.id.nav_safety -> safetyFragment
                R.id.nav_messages -> messagesFragment
                else -> return@setOnItemSelectedListener false
            }
            showFragment(fragment)
            true
        }
    }

    private fun showFragment(fragment: Fragment) {
        try {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commitAllowingStateLoss()
        } catch (e: Throwable) {
            android.util.Log.e("MainActivity", "Fragment 전환 크래시", e)
        }
    }
}
