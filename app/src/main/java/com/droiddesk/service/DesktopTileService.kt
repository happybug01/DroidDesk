package com.droiddesk.service

import android.service.quicksettings.QuickSettingsService
import android.service.quicksettings.Tile

class DesktopTileService : QuickSettingsService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (DesktopService.isRunning(this)) {
            DesktopService.stop(this)
        } else {
            DesktopService.start(this)
        }
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        tile.state = if (DesktopService.isRunning(this)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
