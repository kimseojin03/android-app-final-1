package com.barodaepi.app.ui

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.barodaepi.app.databinding.FragmentSafetyBinding
import com.barodaepi.app.service.LocationService
import com.barodaepi.app.service.OfflineKnowledge
import com.barodaepi.app.util.LocationCache
import com.barodaepi.app.util.MedicalCard
import com.barodaepi.app.util.MedicalCardStorage
import com.barodaepi.app.util.SirenHelper
import kotlinx.coroutines.launch

/**
 * ★ 차별점 종합 화면: "안전 도구함"
 *
 * 1) SOS 큰 카드 → SosActivity
 * 2) 응급 의료카드 → 본인 정보 (혈액형, 알러지, 비상연락처)
 * 3) 사이렌 모드 → 알람 최대 볼륨
 * 4) 손전등 토글 → 카메라 플래시
 * 5) 위치 공유 → SMS 자동 작성
 * 6) 오프라인 안전 가이드 → 14개 카테고리 즉시 답변
 * 7) 무작위 꿀팁 → 21개 중 1개 표시
 */
class SafetyFragment : Fragment() {

    private var _binding: FragmentSafetyBinding? = null
    private val binding get() = _binding!!
    private var flashOn = false
    private var flashCameraId: String? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSafetyBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // SOS
        binding.cardSos.setOnClickListener {
            startActivity(Intent(requireContext(), SosActivity::class.java))
        }

        // 의료카드
        renderMedicalCard()
        binding.cardMedical.setOnClickListener { showMedicalCardDialog() }

        // 사이렌
        binding.cardSiren.setOnClickListener { toggleSiren() }

        // 손전등
        binding.cardFlashlight.setOnClickListener { toggleFlashlight() }

        // 위치 공유
        binding.cardShareLoc.setOnClickListener { shareLocationSms() }

        // 오프라인 가이드 리스트
        binding.rvOffline.layoutManager = LinearLayoutManager(requireContext())
        binding.rvOffline.adapter = OfflineCategoryAdapter(OfflineKnowledge.quickQuestions) { q ->
            showCategoryDialog(q)
        }

        // 꿀팁
        showRandomTip()
        binding.btnNextTip.setOnClickListener { showRandomTip() }
    }

    // ---------------- 의료카드 ----------------

    private fun renderMedicalCard() {
        val card = MedicalCardStorage.load(requireContext())
        if (card.isEmpty) {
            binding.tvMedicalName.visibility = View.GONE
            binding.tvMedicalBlood.visibility = View.GONE
            binding.tvMedicalContact.visibility = View.GONE
            binding.tvMedicalEmpty.visibility = View.VISIBLE
        } else {
            binding.tvMedicalName.visibility = View.VISIBLE
            binding.tvMedicalBlood.visibility = View.VISIBLE
            binding.tvMedicalContact.visibility = View.VISIBLE
            binding.tvMedicalEmpty.visibility = View.GONE
            binding.tvMedicalName.text = card.name.ifBlank { "이름 미입력" }
            binding.tvMedicalBlood.text = card.bloodType.ifBlank { "혈액형 미입력" }
            binding.tvMedicalContact.text = if (card.emergencyContact1.isBlank()) {
                "비상연락처 미입력"
            } else "비상연락: ${card.emergencyContact1}"
        }
    }

    private fun showMedicalCardDialog() {
        val current = MedicalCardStorage.load(requireContext())
        val ctx = requireContext()

        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 30, 50, 10)
        }

        fun makeField(hint: String, initial: String): EditText = EditText(ctx).apply {
            this.hint = hint
            setText(initial)
            inputType = InputType.TYPE_CLASS_TEXT
            setPadding(20, 20, 20, 20)
            container.addView(this)
        }

        val etName = makeField("이름", current.name)
        val etBlood = makeField("혈액형 (예: O+)", current.bloodType)
        val etAllergies = makeField("알러지", current.allergies)
        val etConditions = makeField("지병/복용약", current.conditions)
        val etContact1 = makeField("비상연락처 1 (이름:전화)", current.emergencyContact1)
        val etContact2 = makeField("비상연락처 2", current.emergencyContact2)

        AlertDialog.Builder(ctx)
            .setTitle("📇 응급 의료카드")
            .setView(container)
            .setPositiveButton("저장") { _, _ ->
                val card = MedicalCard(
                    name = etName.text.toString().trim(),
                    bloodType = etBlood.text.toString().trim(),
                    allergies = etAllergies.text.toString().trim(),
                    conditions = etConditions.text.toString().trim(),
                    emergencyContact1 = etContact1.text.toString().trim(),
                    emergencyContact2 = etContact2.text.toString().trim()
                )
                MedicalCardStorage.save(ctx, card)
                renderMedicalCard()
                Toast.makeText(ctx, "✓ 의료카드 저장됨", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("취소", null)
            .show()
    }

    // ---------------- 사이렌 ----------------

    private fun toggleSiren() {
        val ctx = requireContext()
        if (SirenHelper.isPlaying()) {
            SirenHelper.stop(ctx)
            binding.tvSirenLabel.text = "사이렌"
            Toast.makeText(ctx, "🔕 사이렌 중지", Toast.LENGTH_SHORT).show()
        } else {
            SirenHelper.start(ctx)
            binding.tvSirenLabel.text = "🔊 ON"
            Toast.makeText(ctx, "🔔 사이렌 시작 — 다시 탭하면 중지", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------------- 손전등 ----------------

    private fun toggleFlashlight() {
        val ctx = requireContext()
        try {
            val camMgr = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            if (flashCameraId == null) {
                flashCameraId = camMgr.cameraIdList.firstOrNull { id ->
                    camMgr.getCameraCharacteristics(id)
                        .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                }
            }
            val id = flashCameraId
            if (id == null) {
                Toast.makeText(ctx, "이 기기는 플래시를 지원하지 않습니다.", Toast.LENGTH_SHORT).show()
                return
            }
            flashOn = !flashOn
            camMgr.setTorchMode(id, flashOn)
            binding.tvFlashlightLabel.text = if (flashOn) "🔆 ON" else "손전등"
        } catch (e: Exception) {
            Toast.makeText(ctx, "플래시 제어 실패: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------------- 위치 공유 ----------------

    private fun shareLocationSms() {
        lifecycleScope.launch {
            val live = LocationService.getCurrentLocation(requireContext())
            val (lat, lng) = if (live != null) {
                live.latitude to live.longitude
            } else {
                LocationCache.load(requireContext()) ?: (37.5665 to 126.9780)
            }

            val text = "긴급 도움 요청. 제 위치: https://maps.google.com/?q=$lat,$lng " +
                    "(위도 $lat, 경도 $lng)"
            try {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    data = Uri.parse("smsto:")
                    putExtra("sms_body", text)
                }
                startActivity(intent)
            } catch (_: Exception) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                startActivity(Intent.createChooser(intent, "위치 공유"))
            }
        }
    }

    // ---------------- 오프라인 카테고리 다이얼로그 ----------------

    private fun showCategoryDialog(q: OfflineKnowledge.QuickQuestion) {
        val answer = OfflineKnowledge.findAnswer(q.query) ?: "정보 없음"
        AlertDialog.Builder(requireContext())
            .setTitle("${q.emoji} ${q.label}")
            .setMessage(answer)
            .setPositiveButton("확인", null)
            .show()
    }

    // ---------------- 무작위 꿀팁 ----------------

    private fun showRandomTip() {
        binding.tvRandomTip.text = OfflineKnowledge.randomTip()
    }

    override fun onPause() {
        super.onPause()
        // 손전등 켜진 채로 화면 떠나면 꺼주기
        if (flashOn) toggleFlashlight()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
