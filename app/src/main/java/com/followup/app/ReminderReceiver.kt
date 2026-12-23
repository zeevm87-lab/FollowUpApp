package com.followup.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("id", 1000)
        val phone = intent.getStringExtra("phone") ?: return
        val contactName = intent.getStringExtra("contact_name") ?: ""
        val label = intent.getStringExtra("label") ?: ""
        val note = intent.getStringExtra("note") ?: ""
        val message = intent.getStringExtra("message") ?: PrefsManager.getDefaultTemplate(context)

        NotificationHelper.showFollowUpReminder(context, id, phone, contactName, label, note, message)
        PrefsManager.removeFollowUp(context, id)
    }
}
