package com.followup.app

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

class QuickScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val phone = intent.getStringExtra("phone") ?: return
        val days = intent.getIntExtra("days", 1)
        val label = intent.getStringExtra("label") ?: "$days ימים"
        val notifId = intent.getIntExtra("notif_id", -1)

        val triggerAt = System.currentTimeMillis() + days * 24L * 60L * 60L * 1000L
        FollowUpScheduler.schedule(context, phone, triggerAt, label)

        if (notifId != -1) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(notifId)
        }

        Toast.makeText(context, "נקבע פולו-אפ ל-$phone בעוד $label", Toast.LENGTH_SHORT).show()
    }
}
