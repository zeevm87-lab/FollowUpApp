package com.followup.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

object FollowUpScheduler {

    fun schedule(context: Context, phoneNumber: String, triggerAtMillis: Long, delayLabel: String): ScheduledFollowUp {
        val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        val item = ScheduledFollowUp(id, phoneNumber, triggerAtMillis, delayLabel)
        PrefsManager.saveFollowUp(context, item)
        setAlarm(context, item)
        return item
    }

    fun setAlarm(context: Context, item: ScheduledFollowUp) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("id", item.id)
            putExtra("phone", item.phoneNumber)
            putExtra("label", item.delayLabel)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            item.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                item.triggerAtMillis,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                item.triggerAtMillis,
                pendingIntent
            )
        }
    }

    fun cancel(context: Context, id: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        PrefsManager.removeFollowUp(context, id)
    }
}
