package com.droiddesk.session

import android.graphics.Rect
import org.json.JSONObject

data class WindowState(
    val packageName: String,
    val label: String,
    val componentClass: String?,
    val bounds: Rect?,
    val order: Int
) {

    fun toJson(): JSONObject = JSONObject().apply {
        put("packageName", packageName)
        put("label", label)
        put("componentClass", componentClass)
        put("order", order)
        bounds?.let { b ->
            put("bounds", JSONObject().apply {
                put("l", b.left)
                put("t", b.top)
                put("r", b.right)
                put("b", b.bottom)
            })
        }
    }

    companion object {
        fun fromJson(o: JSONObject): WindowState {
            val bounds = if (o.has("bounds") && !o.isNull("bounds")) {
                val b = o.getJSONObject("bounds")
                Rect(b.getInt("l"), b.getInt("t"), b.getInt("r"), b.getInt("b"))
            } else {
                null
            }
            return WindowState(
                packageName = o.getString("packageName"),
                label = o.getString("label"),
                componentClass = if (o.isNull("componentClass")) null else o.getString("componentClass"),
                bounds = bounds,
                order = o.optInt("order", 0)
            )
        }
    }
}
