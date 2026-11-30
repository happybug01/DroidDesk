package com.droiddesk.display

import android.hardware.display.DisplayManager
import android.view.Display

object DisplayMonitor {

    const val EXTRA_DISPLAY_ID = "com.droiddesk.extra.DISPLAY_ID"

    fun presentationDisplays(displayManager: DisplayManager): List<Display> =
        displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .filter { it.displayId != Display.DEFAULT_DISPLAY }
            .sortedBy { it.displayId }

    fun find(displayManager: DisplayManager, displayId: Int): Display? =
        presentationDisplays(displayManager).firstOrNull { it.displayId == displayId }
}
