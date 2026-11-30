package com.droiddesk.model

import android.graphics.drawable.Drawable

data class TaskInfo(
    val taskId: Int,
    val label: String,
    val packageName: String,
    val icon: Drawable?
)
