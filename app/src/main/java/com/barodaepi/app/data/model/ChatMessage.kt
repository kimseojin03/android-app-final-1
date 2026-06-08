package com.barodaepi.app.data.model

/**
 * AI 채팅 메시지 모델.
 * fromUser: true 면 사용자 말풍선(오른쪽), false 면 AI 말풍선(왼쪽).
 */
data class ChatMessage(
    val text: String,
    val fromUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
