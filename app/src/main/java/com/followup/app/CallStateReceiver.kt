package com.followup.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.TelephonyManager

class CallStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val prevState = PrefsManager.getLastCallState(context)

        if (state == TelephonyManager.EXTRA_STATE_OFFHOOK &&
            prevState != TelephonyManager.EXTRA_STATE_OFFHOOK
        ) {
            PrefsManager.setCallStartTime(context, System.currentTimeMillis())
        }

        PrefsManager.setLastCallState(context, state)

        if (state == TelephonyManager.EXTRA_STATE_IDLE) {
            val startTime = PrefsManager.getCallStartTime(context)
            PrefsManager.setCallStartTime(context, 0L)

            val measuredSec = if (startTime > 0L) {
                ((System.currentTimeMillis() - startTime) / 1000L).coerceAtLeast(0L)
            } else {
                0L
            }

            schedulePostCallCheck(context, measuredSec)
        }
    }

    private fun schedulePostCallCheck(context: Context, measuredSec: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val checkIntent = Intent(context, PostCallCheckReceiver::class.java).apply {
            putExtra("measured_sec", measuredSec)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            99001,
            checkIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val triggerAt = System.currentTimeMillis() + 2500L
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }
}
