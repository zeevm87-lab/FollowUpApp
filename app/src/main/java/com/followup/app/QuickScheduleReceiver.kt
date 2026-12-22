package com.followup.app

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

class QuickScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val phone = intent.getStringExtra("phone") ?: return
        val contactName = intent.getStringExtra("contact_name") ?: ""
        val days = intent.getIntExtra("days", 1)
        val label = intent.getStringExtra("label") ?: "$days ימים"
        val notifId = intent.getIntExtra("notif_id", -1)

        val triggerAt = FollowUpScheduler.calcDaysAtTenAm(days)
        FollowUpScheduler.schedule(context, phone, contactName, triggerAt, label, "")

        if (notifId != -1) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(notifId)
        }

        val display = ContactHelper.formatDisplayTitle(contactName, phone)
        Toast.makeText(context, "נקבע פולו-אפ ל-$display (10:00)", Toast.LENGTH_SHORT).show()
    }
}
