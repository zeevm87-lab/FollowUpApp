package com.followup.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object FollowUpScheduler {

    fun calcDaysAtTenAm(context: Context, days: Int): Long {
        val skipDays = PrefsManager.getSkipDays(context)
        val hour = PrefsManager.getDefaultReminderHour(context)
        val minute = PrefsManager.getDefaultReminderMinute(context)
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, days)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (skipDays.isNotEmpty() && skipDays.size < 7) {
            var guard = 0
            while (skipDays.contains(cal.get(Calendar.DAY_OF_WEEK)) && guard < 7) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                guard++
            }
        }
        return cal.timeInMillis
    }

    fun schedule(
        context: Context,
        phoneNumber: String,
        contactName: String,
        triggerAtMillis: Long,
        delayLabel: String,
        note: String,
        message: String = PrefsManager.getDefaultTemplate(context)
    ): ScheduledFollowUp {
        val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        val finalMsg = message.ifBlank { PrefsManager.getDefaultTemplate(context) }
        val item = ScheduledFollowUp(id, phoneNumber, contactName, triggerAtMillis, delayLabel, note, finalMsg)
        PrefsManager.saveFollowUp(context, item)
        setAlarm(context, item)
        return item
    }

    fun update(context: Context, item: ScheduledFollowUp) {
        PrefsManager.saveFollowUp(context, item)
        setAlarm(context, item)
    }

    fun setAlarm(context: Context, item: ScheduledFollowUp) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("id", item.id)
            putExtra("phone", item.phoneNumber)
            putExtra("contact_name", item.contactName)
            putExtra("label", item.delayLabel)
            putExtra("note", item.note)
            putExtra("message", item.message)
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
