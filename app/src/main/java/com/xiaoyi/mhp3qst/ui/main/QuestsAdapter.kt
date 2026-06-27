package com.xiaoyi.mhp3qst.ui.main

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.xiaoyi.mhp3qst.R
import com.xiaoyi.mhp3qst.data.Quest
import com.xiaoyi.mhp3qst.databinding.ItemQuestBinding

/**
 * RecyclerView adapter for the managed quest list.
 *
 * Emits click events for the activate/export/delete actions via [callbacks].
 */
class QuestsAdapter(
    private val callbacks: Callbacks
) : ListAdapter<Quest, QuestsAdapter.QuestViewHolder>(DIFF) {

    interface Callbacks {
        fun onActivate(quest: Quest)
        fun onExport(quest: Quest)
        fun onDelete(quest: Quest)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): QuestViewHolder {
        val binding = ItemQuestBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return QuestViewHolder(binding)
    }

    override fun onBindViewHolder(holder: QuestViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class QuestViewHolder(private val binding: ItemQuestBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(quest: Quest) {
            binding.tvQuestName.text = quest.name
            binding.tvQuestStatus.visibility =
                if (quest.isActive) android.view.View.VISIBLE else android.view.View.GONE

            // Load the quest icon if available.
            val iconPath = quest.iconPath
            if (iconPath != null) {
                val bmp = runCatching {
                    android.graphics.BitmapFactory.decodeFile(iconPath)
                }.getOrNull()
                if (bmp != null) {
                    binding.ivQuestIcon.setImageBitmap(bmp)
                } else {
                    binding.ivQuestIcon.setImageResource(
                        com.xiaoyi.mhp3qst.R.mipmap.ic_launcher
                    )
                }
            } else {
                binding.ivQuestIcon.setImageResource(
                    com.xiaoyi.mhp3qst.R.mipmap.ic_launcher
                )
            }

            // Activate icon: circle when inactive, checkmark when active.
            binding.btnActivate.setImageResource(
                if (quest.isActive) R.drawable.ic_check else R.drawable.ic_circle
            )
            binding.btnActivate.setOnClickListener { callbacks.onActivate(quest) }
            // Export icon: share-specific icon.
            binding.btnExport.setImageResource(R.drawable.ic_share)
            binding.btnExport.setOnClickListener { callbacks.onExport(quest) }
            binding.btnDelete.setOnClickListener { callbacks.onDelete(quest) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Quest>() {
            override fun areItemsTheSame(oldItem: Quest, newItem: Quest): Boolean =
                oldItem.dirName == newItem.dirName

            override fun areContentsTheSame(oldItem: Quest, newItem: Quest): Boolean =
                oldItem == newItem
        }
    }
}
