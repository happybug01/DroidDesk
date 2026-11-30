package com.droiddesk.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.droiddesk.service.DesktopService
import com.droiddesk.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            if (SettingsRepository(context).startOnBootEnabled()) {
                try {
                    DesktopService.start(context)
                } catch (_: IllegalStateException) {
                }
            }
        }
    }
}
