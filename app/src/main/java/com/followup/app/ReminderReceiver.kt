package com.followup.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("id", 1000)
        val phone = intent.getStringExtra("phone") ?: return
        val label = intent.getStringExtra("label") ?: "זמן מה"

        NotificationHelper.showFollowUpReminder(context, id, phone, label)
        PrefsManager.removeFollowUp(context, id)
    }
}
