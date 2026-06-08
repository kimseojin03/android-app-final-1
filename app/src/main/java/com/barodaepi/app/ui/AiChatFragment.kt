package com.barodaepi.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.barodaepi.app.data.model.ChatMessage
import com.barodaepi.app.databinding.FragmentAiChatBinding
import com.barodaepi.app.service.AiChatService
import com.barodaepi.app.service.LocationService
import com.barodaepi.app.service.OfflineKnowledge
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch

/**
 * AI 채팅 화면 (빠른 질문 칩 포함).
 */
class AiChatFragment : Fragment() {

    private var _binding: FragmentAiChatBinding? = null
    private val binding get() = _binding!!
    private val adapter = ChatAdapter()

    private var userLat: Double? = null
    private var userLng: Double? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAiChatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.rvChat.layoutManager = LinearLayoutManager(requireContext()).apply {
            stackFromEnd = true
        }
        binding.rvChat.adapter = adapter

        // 빠른 질문 칩 동적 생성
        setupQuickQuestionChips()

        binding.btnSend.setOnClickListener { sendCurrentInput() }
        binding.etInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendCurrentInput(); true
            } else false
        }

        lifecycleScope.launch {
            val loc = LocationService.getCurrentLocation(requireContext())
            userLat = loc?.latitude
            userLng = loc?.longitude

            binding.tvBanner.text = "재난 대비 가이드를 분석 중입니다..."
            val banner = AiChatService.fetchPreparationBanner(userLat, userLng)
            binding.tvBanner.text = banner

            adapter.add(
                ChatMessage(
                    "안녕하세요! 저는 재난 안전 AI 가이드 '바로대피'입니다.\n\n" +
                            "위에 있는 빠른 질문을 눌러보거나, 직접 궁금한 것을 물어보세요.\n\n" +
                            "💡 ${OfflineKnowledge.randomTip()}",
                    fromUser = false
                )
            )
        }
    }

    private fun setupQuickQuestionChips() {
        OfflineKnowledge.quickQuestions.forEach { q ->
            val chip = Chip(requireContext()).apply {
                text = "${q.emoji} ${q.label}"
                isClickable = true
                isCheckable = false
                textSize = 12f
                setOnClickListener {
                    binding.etInput.setText(q.query)
                    sendCurrentInput()
                }
            }
            binding.quickChips.addView(chip)
        }
    }

    private fun sendCurrentInput() {
        val text = binding.etInput.text?.toString()?.trim().orEmpty()
        if (text.isBlank()) return

        adapter.add(ChatMessage(text, fromUser = true))
        binding.etInput.setText("")
        binding.rvChat.scrollToPosition(adapter.itemCount - 1)
        binding.progressBar.visibility = View.VISIBLE

        lifecycleScope.launch {
            val response = AiChatService.ask(text, userLat, userLng)
            adapter.add(ChatMessage(response, fromUser = false))
            binding.rvChat.scrollToPosition(adapter.itemCount - 1)
            binding.progressBar.visibility = View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
