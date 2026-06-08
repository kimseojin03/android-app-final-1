package com.barodaepi.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.barodaepi.app.R
import com.barodaepi.app.service.OfflineKnowledge

/**
 * 오프라인 지식 카테고리 리스트 어댑터.
 */
class OfflineCategoryAdapter(
    private val items: List<OfflineKnowledge.QuickQuestion>,
    private val onItemClick: (OfflineKnowledge.QuickQuestion) -> Unit
) : RecyclerView.Adapter<OfflineCategoryAdapter.VH>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_offline_category, parent, false)
        return VH(v)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val q = items[position]
        holder.tvEmoji.text = q.emoji
        holder.tvLabel.text = q.label
        holder.itemView.setOnClickListener { onItemClick(q) }
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvEmoji: TextView = view.findViewById(R.id.tvEmoji)
        val tvLabel: TextView = view.findViewById(R.id.tvLabel)
    }
}
