package com.followup.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat

class PostCallCheckReceiver : BroadcastReceiver() {

    private data class CallRecord(val number: String, val durationSec: Long, val dateMillis: Long)

    override fun onReceive(context: Context, intent: Intent) {
        val measuredSec = intent.getLongExtra("measured_sec", 0L)
        try {
            val lastCall = getLastCallRecord(context)
            if (lastCall == null) {
                PrefsManager.setLastCallDebug(context, "שיחה הסתיימה, אך לא נמצאה רשומה ביומן השיחות (בדוק הרשאות)")
                return
            }

            // Avoid duplicate notifications for the exact same call
            if (lastCall.dateMillis == PrefsManager.getLastNotifiedCallDate(context)) {
                return
            }

            // Only notify for calls that ended recently (within the last 45 seconds)
            val callEndApprox = lastCall.dateMillis + (lastCall.durationSec * 1000L)
            val ageMs = System.currentTimeMillis() - callEndApprox
            if (ageMs > 45_000L) {
                return
            }

            val minSec = PrefsManager.getMinCallDurationSeconds(context).toLong()
            val effectiveDuration = maxOf(lastCall.durationSec, measuredSec)

            PrefsManager.setLastNotifiedCallDate(context, lastCall.dateMillis)

            if (effectiveDuration >= minSec) {
                val contactName = ContactHelper.getContactName(context, lastCall.number)
                NotificationHelper.showPostCallNotification(context, lastCall.number, contactName)
                PrefsManager.setLastCallDebug(
                    context,
                    "שיחה אחרונה: ${lastCall.number} (${effectiveDuration} שנ') — הוקפצה התראה"
                )
            } else {
                PrefsManager.setLastCallDebug(
                    context,
                    "שיחה אחרונה: ${lastCall.number} (${effectiveDuration} שנ') — סוננה (מתחת ל-$minSec שנ')"
                )
            }
        } catch (e: Exception) {
            PrefsManager.setLastCallDebug(context, "שגיאה בזיהוי שיחה: ${e.message}")
        }
    }

    private fun getLastCallRecord(context: Context): CallRecord? {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return null

        val cursor = context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DURATION, CallLog.Calls.DATE),
            null,
            null,
            "${CallLog.Calls.DATE} DESC"
        )
        cursor?.use {
            if (it.moveToFirst()) {
                val number = it.getString(0) ?: return null
                val duration = it.getLong(1)
                val date = it.getLong(2)
                return CallRecord(number, duration, date)
            }
        }
        return null
    }
}
