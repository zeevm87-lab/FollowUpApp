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
        PrefsManager.setLastCallState(context, state)

        val wasInCall = prevState == TelephonyManager.EXTRA_STATE_OFFHOOK ||
                prevState == TelephonyManager.EXTRA_STATE_RINGING

        if (state == TelephonyManager.EXTRA_STATE_IDLE && wasInCall) {
            val pendingResult = goAsync()
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    val number = getLastCallNumber(context)
                    if (!number.isNullOrBlank()) {
                        NotificationHelper.showPostCallNotification(context, number)
                    }
                } finally {
                    pendingResult.finish()
                }
            }, 1500)
        }
    }

    private fun getLastCallNumber(context: Context): String? {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return null

        val cursor = context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.NUMBER),
            null,
            null,
            "${CallLog.Calls.DATE} DESC"
        )
        cursor?.use {
            if (it.moveToFirst()) {
                return it.getString(0)
            }
        }
        return null
    }
}
