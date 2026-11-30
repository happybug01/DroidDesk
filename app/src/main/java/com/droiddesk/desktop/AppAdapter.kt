package com.droiddesk.desktop

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView
import com.droiddesk.R
import com.droiddesk.model.AppInfo

class AppAdapter(
    context: Context,
    private var items: List<AppInfo>
) : BaseAdapter() {

    private val inflater = LayoutInflater.from(context)

    fun submit(newItems: List<AppInfo>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun getCount(): Int = items.size
    override fun getItem(position: Int): AppInfo = items[position]
    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: inflater.inflate(R.layout.item_app, parent, false)
        val app = items[position]
        view.findViewById<ImageView>(R.id.app_icon).setImageDrawable(app.icon)
        view.findViewById<TextView>(R.id.app_label).text = app.label
        return view
    }
}
