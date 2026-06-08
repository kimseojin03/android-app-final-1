package com.barodaepi.app.ui

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.barodaepi.app.R
import com.barodaepi.app.data.model.DisasterMessage
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 재난문자 카드 어댑터.
 * - 등급(위급/긴급/안전)별 색상
 * - 24시간 이상 지난 메시지는 "지난 알림" 라벨 + 회색 처리
 * - 진행 중인 메시지는 "진행 중" 라벨
 */
class MessageAdapter : RecyclerView.Adapter<MessageAdapter.VH>() {

    private val items = mutableListOf<DisasterMessage>()

    fun submit(list: List<DisasterMessage>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_message, parent, false)
        return VH(v)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val msg = items[position]
        val createdMs = parseTime(msg.createdAt)
        val ageHours = if (createdMs == 0L) -1 else (System.currentTimeMillis() - createdMs) / (60 * 60 * 1000)

        val isPast = ageHours > 24
        val isOngoing = ageHours in 0..6

        // 등급 라벨
        holder.tvLevel.text = msg.level ?: "안내"
        val (bg, fg) = when (msg.level) {
            "위급재난" -> "#FFCDD2" to "#B71C1C"
            "긴급재난" -> "#FFE0B2" to "#E65100"
            else -> "#E3F2FD" to "#1565C0"
        }
        holder.tvLevel.setBackgroundColor(Color.parseColor(bg))
        holder.tvLevel.setTextColor(Color.parseColor(fg))

        holder.tvType.text = msg.type ?: "기타"
        holder.tvTime.text = formatTime(msg.createdAt, ageHours)
        holder.tvRegion.text = msg.region.orEmpty()
        holder.tvContent.text = msg.content.orEmpty()

        // 상태 라벨 (지난 알림 / 진행 중)
        when {
            isOngoing -> {
                holder.tvStatus.text = "🔴 진행 중"
                holder.tvStatus.setTextColor(Color.parseColor("#D32F2F"))
                holder.tvStatus.visibility = View.VISIBLE
                holder.itemView.alpha = 1.0f
            }
            isPast -> {
                holder.tvStatus.text = "✓ 지난 알림"
                holder.tvStatus.setTextColor(Color.parseColor("#9E9E9E"))
                holder.tvStatus.visibility = View.VISIBLE
                holder.itemView.alpha = 0.6f  // 회색 처리
            }
            else -> {
                holder.tvStatus.text = "📡 최근 알림"
                holder.tvStatus.setTextColor(Color.parseColor("#1976D2"))
                holder.tvStatus.visibility = View.VISIBLE
                holder.itemView.alpha = 1.0f
            }
        }
    }

    private fun parseTime(s: String?): Long {
        if (s.isNullOrBlank()) return 0L
        val normalized = s.replace("-", "/").trim()
        return try {
            SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.KOREA).parse(normalized)?.time ?: 0L
        } catch (_: Exception) { 0L }
    }

    private fun formatTime(s: String?, ageHours: Long): String {
        if (s.isNullOrBlank()) return ""
        return when {
            ageHours < 1 -> "방금 전"
            ageHours < 24 -> "${ageHours}시간 전"
            ageHours < 24 * 7 -> "${ageHours / 24}일 전"
            else -> s
        }
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvLevel: TextView = view.findViewById(R.id.tvLevel)
        val tvType: TextView = view.findViewById(R.id.tvType)
        val tvTime: TextView = view.findViewById(R.id.tvTime)
        val tvRegion: TextView = view.findViewById(R.id.tvRegion)
        val tvContent: TextView = view.findViewById(R.id.tvContent)
        val tvStatus: TextView = view.findViewById(R.id.tvStatus)
    }
}
