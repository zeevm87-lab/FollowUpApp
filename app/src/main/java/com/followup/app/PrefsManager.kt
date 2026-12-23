package com.followup.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class ScheduledFollowUp(
    val id: Int,
    val phoneNumber: String,
    val contactName: String,
    val triggerAtMillis: Long,
    val delayLabel: String,
    val note: String,
    val message: String = ""
)

object PrefsManager {
    private const val PREFS_NAME = "followup_prefs"
    private const val KEY_WA_APP = "whatsapp_app"
    private const val KEY_MIN_DURATION = "min_call_duration_sec"
    const val KEY_FOLLOWUPS = "scheduled_followups"
    private const val KEY_LAST_CALL_STATE = "last_call_state"
    private const val KEY_CALL_START_TIME = "call_start_time"
    const val KEY_LAST_CALL_DEBUG = "last_call_debug"
    private const val KEY_ACTIVE_CALL_NUMBER = "active_call_number"
    private const val KEY_LAST_POST_CALL_NOTIF_TIME = "last_post_call_notif_time"

    const val WA_REGULAR = "com.whatsapp"
    const val WA_BUSINESS = "com.whatsapp.w4b"

    const val DEFAULT_MIN_DURATION_SEC = 25

    fun getDefaultTemplate(context: Context): String =
        context.getString(R.string.default_wa_template)

    fun getPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getWhatsAppPackage(context: Context): String =
        getPrefs(context).getString(KEY_WA_APP, WA_REGULAR) ?: WA_REGULAR

    fun setWhatsAppPackage(context: Context, pkg: String) {
        getPrefs(context).edit().putString(KEY_WA_APP, pkg).apply()
    }

    fun getMinCallDurationSeconds(context: Context): Int =
        getPrefs(context).getInt(KEY_MIN_DURATION, DEFAULT_MIN_DURATION_SEC)

    fun setMinCallDurationSeconds(context: Context, seconds: Int) {
        getPrefs(context).edit().putInt(KEY_MIN_DURATION, seconds.coerceAtLeast(0)).apply()
    }

    fun getLastCallState(context: Context): String =
        getPrefs(context).getString(KEY_LAST_CALL_STATE, "IDLE") ?: "IDLE"

    fun setLastCallState(context: Context, state: String) {
        getPrefs(context).edit().putString(KEY_LAST_CALL_STATE, state).commit()
    }

    fun getCallStartTime(context: Context): Long =
        getPrefs(context).getLong(KEY_CALL_START_TIME, 0L)

    fun setCallStartTime(context: Context, millis: Long) {
        getPrefs(context).edit().putLong(KEY_CALL_START_TIME, millis).commit()
    }

    fun getLastCallDebug(context: Context): String =
        getPrefs(context).getString(KEY_LAST_CALL_DEBUG, "") ?: ""

    fun setLastCallDebug(context: Context, info: String) {
        getPrefs(context).edit().putString(KEY_LAST_CALL_DEBUG, info).apply()
    }

    fun getActiveCallNumber(context: Context): String =
        getPrefs(context).getString(KEY_ACTIVE_CALL_NUMBER, "") ?: ""

    fun setActiveCallNumber(context: Context, number: String) {
        getPrefs(context).edit().putString(KEY_ACTIVE_CALL_NUMBER, number).commit()
    }

    fun getLastPostCallNotifTime(context: Context): Long =
        getPrefs(context).getLong(KEY_LAST_POST_CALL_NOTIF_TIME, 0L)

    fun setLastPostCallNotifTime(context: Context, millis: Long) {
        getPrefs(context).edit().putLong(KEY_LAST_POST_CALL_NOTIF_TIME, millis).commit()
    }

    fun saveFollowUp(context: Context, item: ScheduledFollowUp) {
        val list = getFollowUps(context).toMutableList()
        list.removeAll { it.id == item.id }
        list.add(item)
        persistList(context, list)
    }

    fun removeFollowUp(context: Context, id: Int) {
        val list = getFollowUps(context).filter { it.id != id }
        persistList(context, list)
    }

    fun getFollowUps(context: Context): List<ScheduledFollowUp> {
        val raw = getPrefs(context).getString(KEY_FOLLOWUPS, "[]") ?: "[]"
        val arr = JSONArray(raw)
        val defaultTpl = getDefaultTemplate(context)
        val result = mutableListOf<ScheduledFollowUp>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            result.add(
                ScheduledFollowUp(
                    id = obj.getInt("id"),
                    phoneNumber = obj.getString("phoneNumber"),
                    contactName = obj.optString("contactName", ""),
                    triggerAtMillis = obj.getLong("triggerAtMillis"),
                    delayLabel = obj.optString("delayLabel", ""),
                    note = obj.optString("note", ""),
                    message = obj.optString("message", defaultTpl).ifBlank { defaultTpl }
                )
            )
        }
        return result.sortedBy { it.triggerAtMillis }
    }

    private fun persistList(context: Context, list: List<ScheduledFollowUp>) {
        val arr = JSONArray()
        for (item in list) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("phoneNumber", item.phoneNumber)
                put("contactName", item.contactName)
                put("triggerAtMillis", item.triggerAtMillis)
                put("delayLabel", item.delayLabel)
                put("note", item.note)
                put("message", item.message)
            }
            arr.put(obj)
        }
        getPrefs(context).edit().putString(KEY_FOLLOWUPS, arr.toString()).apply()
    }
}
