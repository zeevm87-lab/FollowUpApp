package com.followup.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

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

        val wasInCall = prevState == TelephonyManager.EXTRA_STATE_OFFHOOK ||
                prevState == TelephonyManager.EXTRA_STATE_RINGING

        if (state == TelephonyManager.EXTRA_STATE_IDLE && wasInCall) {
            val startTime = PrefsManager.getCallStartTime(context)
            PrefsManager.setCallStartTime(context, 0L)

            val measuredSec = if (prevState == TelephonyManager.EXTRA_STATE_OFFHOOK && startTime > 0L) {
                ((System.currentTimeMillis() - startTime) / 1000L).coerceAtLeast(0L)
            } else {
                0L
            }

            val pendingResult = goAsync()
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    val minSec = PrefsManager.getMinCallDurationSeconds(context).toLong()
                    val lastCall = getLastCallInfo(context)
                    if (lastCall == null) {
                        PrefsManager.setLastCallDebug(context, "שיחה הסתיימה, אך לא נמצאה רשומה ביומן השיחות (בדוק הרשאות)")
                    } else {
                        val number = lastCall.first
                        val callLogDuration = lastCall.second
                        val effectiveDuration = maxOf(callLogDuration, measuredSec)

                        if (effectiveDuration >= minSec) {
                            val contactName = ContactHelper.getContactName(context, number)
                            NotificationHelper.showPostCallNotification(context, number, contactName)
                            PrefsManager.setLastCallDebug(
                                context,
                                "שיחה אחרונה: $number (${effectiveDuration} שנ') — הוקפצה התראה"
                            )
                        } else {
                            PrefsManager.setLastCallDebug(
                                context,
                                "שיחה אחרונה: $number (${effectiveDuration} שנ') — סוננה (מתחת ל-$minSec שנ')"
                            )
                        }
                    }
                } catch (e: Exception) {
                    PrefsManager.setLastCallDebug(context, "שגיאה בזיהוי שיחה: ${e.message}")
                } finally {
                    pendingResult.finish()
                }
            }, 2200)
        }
    }

    private fun getLastCallInfo(context: Context): Pair<String, Long>? {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return null

        val cursor = context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DURATION),
            null,
            null,
            "${CallLog.Calls.DATE} DESC"
        )
        cursor?.use {
            if (it.moveToFirst()) {
                val number = it.getString(0) ?: return null
                val duration = it.getLong(1)
                return Pair(number, duration)
            }
        }
        return null
    }
}
