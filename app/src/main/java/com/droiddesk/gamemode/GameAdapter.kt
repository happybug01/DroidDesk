package com.droiddesk.gamemode

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.droiddesk.R
import com.droiddesk.model.AppInfo
import com.google.android.material.card.MaterialCardView

class GameAdapter(
    private val onClick: (AppInfo) -> Unit,
    private val isSelected: (Int) -> Boolean
) : RecyclerView.Adapter<GameAdapter.ViewHolder>() {

    private var items: List<AppInfo> = emptyList()

    fun submit(newItems: List<AppInfo>) {
        items = newItems
        notifyDataSetChanged()
    }

    fun setSelected(index: Int) {
        notifyDataSetChanged()
    }

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        init {
            view.setOnClickListener {
                val position = bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) onClick(items[position])
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_game, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val app = items[position]
        holder.itemView.findViewById<ImageView>(R.id.game_icon).setImageDrawable(app.icon)
        holder.itemView.findViewById<TextView>(R.id.game_label).text = app.label
        val card = holder.itemView as MaterialCardView
        val selected = isSelected(position)
        card.strokeColor = if (selected) {
            ContextCompat.getColor(holder.itemView.context, R.color.accent)
        } else {
            Color.TRANSPARENT
        }
        card.scaleX = if (selected) 1.06f else 1f
        card.scaleY = if (selected) 1.06f else 1f
    }

    override fun getItemCount(): Int = items.size
}
