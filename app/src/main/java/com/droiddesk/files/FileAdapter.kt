package com.droiddesk.files

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.droiddesk.R
import com.droiddesk.util.PhoneFiles
import java.util.Locale

class FileAdapter(
    private val onClick: (PhoneFiles.FileEntry) -> Unit,
    private val onLongClick: (View, PhoneFiles.FileEntry) -> Unit
) : RecyclerView.Adapter<FileAdapter.ViewHolder>() {

    private var items: List<PhoneFiles.FileEntry> = emptyList()

    fun submit(newItems: List<PhoneFiles.FileEntry>) {
        items = newItems
        notifyDataSetChanged()
    }

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        init {
            view.setOnClickListener {
                val position = bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) onClick(items[position])
            }
            view.setOnLongClickListener {
                val position = bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onLongClick(view, items[position])
                    true
                } else {
                    false
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_file, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val entry = items[position]
        val iconRes = when {
            entry.mime?.startsWith("image/") == true -> R.drawable.ic_image
            entry.mime?.startsWith("video/") == true -> R.drawable.ic_video
            entry.mime?.startsWith("audio/") == true -> R.drawable.ic_audio
            else -> R.drawable.ic_file
        }
        holder.itemView.findViewById<ImageView>(R.id.file_icon).setImageResource(iconRes)
        holder.itemView.findViewById<TextView>(R.id.file_name).text = entry.name
        holder.itemView.findViewById<TextView>(R.id.file_size).text = formatSize(entry.size)
    }

    override fun getItemCount(): Int = items.size

    private fun formatSize(size: Long): String {
        return when {
            size >= 1_000_000_000L -> String.format(Locale.getDefault(), "%.1f Go", size / 1e9)
            size >= 1_000_000L -> String.format(Locale.getDefault(), "%.1f Mo", size / 1e6)
            size >= 1_000L -> String.format(Locale.getDefault(), "%.1f Ko", size / 1e3)
            else -> "$size o"
        }
    }
}
