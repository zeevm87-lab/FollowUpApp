package com.followup.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        CallMonitorService.start(context)
        val now = System.currentTimeMillis()
        for (item in PrefsManager.getFollowUps(context)) {
            if (item.triggerAtMillis > now) {
                FollowUpScheduler.setAlarm(context, item)
            }
        }
    }
}
