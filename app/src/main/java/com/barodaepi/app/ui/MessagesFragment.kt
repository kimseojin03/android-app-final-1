package com.barodaepi.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.barodaepi.app.data.model.DisasterMessage
import com.barodaepi.app.databinding.FragmentMessagesBinding
import com.barodaepi.app.service.DisasterService
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 재난문자 리스트 화면 (7일 이내).
 * - 상단 통계: "최근 7일간 N건 (진행 중 X, 지난 알림 Y)"
 * - 진행 중 / 최근 알림 / 지난 알림 라벨 표시
 * - 시간 역순 정렬
 */
class MessagesFragment : Fragment() {

    private var _binding: FragmentMessagesBinding? = null
    private val binding get() = _binding!!
    private val adapter = MessageAdapter()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMessagesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.rvMessages.layoutManager = LinearLayoutManager(requireContext())
        binding.rvMessages.adapter = adapter
        binding.btnReload.setOnClickListener { loadMessages() }
        loadMessages()
    }

    private fun loadMessages() {
        binding.progressBar.visibility = View.VISIBLE
        binding.tvEmpty.visibility = View.GONE

        lifecycleScope.launch {
            val raw = DisasterService.fetchRecentMessages(numRows = 50)

            // 시간 역순 정렬
            val sorted = raw.sortedByDescending { parseTime(it.createdAt) }

            // 상태별 카운트
            val now = System.currentTimeMillis()
            var ongoing = 0
            var recent = 0
            var past = 0
            sorted.forEach { msg ->
                val ms = parseTime(msg.createdAt)
                val hours = if (ms == 0L) -1 else (now - ms) / (60 * 60 * 1000)
                when {
                    hours in 0..6 -> ongoing++
                    hours in 7..24 -> recent++
                    hours > 24 -> past++
                    else -> recent++
                }
            }

            binding.tvSummary.text = "최근 7일간 ${sorted.size}건  ·  🔴 진행 중 ${ongoing}  ·  📡 최근 ${recent}  ·  ✓ 지난 ${past}"
            adapter.submit(sorted)

            binding.progressBar.visibility = View.GONE
            binding.tvEmpty.visibility = if (sorted.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun parseTime(s: String?): Long {
        if (s.isNullOrBlank()) return 0L
        val normalized = s.replace("-", "/").trim()
        return try {
            SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.KOREA).parse(normalized)?.time ?: 0L
        } catch (_: Exception) { 0L }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
