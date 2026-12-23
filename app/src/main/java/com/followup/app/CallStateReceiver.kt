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
        @Suppress("DEPRECATION")
        val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        if (!incomingNumber.isNullOrBlank()) {
            PrefsManager.setActiveCallNumber(context, incomingNumber)
        }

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
            val now = System.currentTimeMillis()
            // Debounce duplicate IDLE broadcasts within 4 seconds
            if (now - PrefsManager.getLastPostCallNotifTime(context) < 4000L) {
                return
            }

            val startTime = PrefsManager.getCallStartTime(context)
            val savedNumber = PrefsManager.getActiveCallNumber(context)
            PrefsManager.setCallStartTime(context, 0L)
            PrefsManager.setActiveCallNumber(context, "")

            val measuredSec = if (startTime > 0L) {
                ((now - startTime) / 1000L).coerceAtLeast(0L)
            } else {
                0L
            }
            val minSec = PrefsManager.getMinCallDurationSeconds(context).toLong()

            // Fast path: if we already have the number from the call intent, show notification immediately (0ms delay)
            if (savedNumber.isNotBlank()) {
                PrefsManager.setLastPostCallNotifTime(context, now)
                if (measuredSec >= minSec) {
                    val contactName = ContactHelper.getContactName(context, savedNumber)
                    NotificationHelper.showPostCallNotification(context, savedNumber, contactName)
                    PrefsManager.setLastCallDebug(
                        context,
                        "שיחה אחרונה: $savedNumber (${measuredSec} שנ') — הוקפצה התראה"
                    )
                } else {
                    PrefsManager.setLastCallDebug(
                        context,
                        "שיחה אחרונה: $savedNumber (${measuredSec} שנ') — סוננה (מתחת ל-$minSec שנ')"
                    )
                }
                return
            }

            // Fallback path: read last number from CallLog after short 800ms delay (like v1)
            val pendingResult = goAsync()
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    val lastCall = getLastCallInfo(context)
                    if (lastCall != null) {
                        val number = lastCall.first
                        val effectiveDuration = maxOf(lastCall.second, measuredSec)
                        PrefsManager.setLastPostCallNotifTime(context, System.currentTimeMillis())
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
                } finally {
                    pendingResult.finish()
                }
            }, 800)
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
