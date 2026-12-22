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
    companion object {
        private const val MIN_CALL_DURATION_SECONDS = 25L
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val prevState = PrefsManager.getLastCallState(context)
        PrefsManager.setLastCallState(context, state)

        val wasInCall = prevState == TelephonyManager.EXTRA_STATE_OFFHOOK ||
                prevState == TelephonyManager.EXTRA_STATE_RINGING

        if (state == TelephonyManager.EXTRA_STATE_IDLE && wasInCall) {
            val pendingResult = goAsync()
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    val lastCall = getLastCallInfo(context)
                    if (lastCall != null && lastCall.second > MIN_CALL_DURATION_SECONDS) {
                        val number = lastCall.first
                        val contactName = ContactHelper.getContactName(context, number)
                        NotificationHelper.showPostCallNotification(context, number, contactName)
                    }
                } finally {
                    pendingResult.finish()
                }
            }, 2500)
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
