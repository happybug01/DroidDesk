package com.droiddesk.desktop

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.droiddesk.R
import com.droiddesk.model.TaskInfo

class TaskAdapter(
    private val onClick: (TaskInfo) -> Unit,
    private val onLongClick: (View, TaskInfo) -> Unit
) : RecyclerView.Adapter<TaskAdapter.ViewHolder>() {

    private var items: List<TaskInfo> = emptyList()

    fun submit(newItems: List<TaskInfo>) {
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
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_task, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val task = items[position]
        val icon = task.icon
            ?: holder.itemView.context.getDrawable(R.drawable.ic_desktop)
        holder.itemView.findViewById<ImageView>(R.id.task_icon).setImageDrawable(icon)
        holder.itemView.findViewById<TextView>(R.id.task_label).text = task.label
    }

    override fun getItemCount(): Int = items.size
}
