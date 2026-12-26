package com.followup.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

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
    const val KEY_IGNORED_NUMBERS = "ignored_numbers"
    private const val KEY_SKIP_DAYS = "skip_days_of_week"
    private const val KEY_DEFAULT_WA_MESSAGE = "default_wa_message"
    private const val KEY_DEFAULT_HOUR = "default_reminder_hour"
    private const val KEY_DEFAULT_MINUTE = "default_reminder_minute"

    const val WA_REGULAR = "com.whatsapp"
    const val WA_BUSINESS = "com.whatsapp.w4b"

    const val DEFAULT_MIN_DURATION_SEC = 25
    const val DEFAULT_REMINDER_HOUR = 10
    const val DEFAULT_REMINDER_MINUTE = 0

    fun getDefaultTemplate(context: Context): String {
        val saved = getPrefs(context).getString(KEY_DEFAULT_WA_MESSAGE, null)?.trim()
        return if (!saved.isNullOrEmpty()) saved else context.getString(R.string.default_wa_template)
    }

    fun setDefaultTemplate(context: Context, message: String) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) {
            getPrefs(context).edit().remove(KEY_DEFAULT_WA_MESSAGE).apply()
        } else {
            getPrefs(context).edit().putString(KEY_DEFAULT_WA_MESSAGE, trimmed).apply()
        }
    }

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

    fun getDefaultReminderHour(context: Context): Int =
        getPrefs(context).getInt(KEY_DEFAULT_HOUR, DEFAULT_REMINDER_HOUR).coerceIn(0, 23)

    fun getDefaultReminderMinute(context: Context): Int =
        getPrefs(context).getInt(KEY_DEFAULT_MINUTE, DEFAULT_REMINDER_MINUTE).coerceIn(0, 59)

    fun setDefaultReminderTime(context: Context, hour: Int, minute: Int) {
        getPrefs(context).edit()
            .putInt(KEY_DEFAULT_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_DEFAULT_MINUTE, minute.coerceIn(0, 59))
            .apply()
    }

    fun getFormattedDefaultTime(context: Context): String =
        String.format(Locale.US, "%02d:%02d", getDefaultReminderHour(context), getDefaultReminderMinute(context))

    fun normalizePhoneKey(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length >= 9) digits.takeLast(9) else digits
    }

    fun getIgnoredNumbers(context: Context): List<Pair<String, String>> {
        val raw = getPrefs(context).getString(KEY_IGNORED_NUMBERS, "[]") ?: "[]"
        val arr = JSONArray(raw)
        val result = mutableListOf<Pair<String, String>>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            result.add(Pair(obj.getString("key"), obj.optString("label", obj.getString("key"))))
        }
        return result
    }

    fun isNumberIgnored(context: Context, phoneNumber: String): Boolean {
        val key = normalizePhoneKey(phoneNumber)
        if (key.isBlank()) return false
        return getIgnoredNumbers(context).any { it.first == key }
    }

    fun addIgnoredNumber(context: Context, phoneNumber: String, displayLabel: String) {
        val key = normalizePhoneKey(phoneNumber)
        if (key.isBlank()) return
        val list = getIgnoredNumbers(context).toMutableList()
        if (list.none { it.first == key }) {
            list.add(Pair(key, displayLabel.ifBlank { phoneNumber }))
            persistIgnoredNumbers(context, list)
        }
    }

    fun removeIgnoredNumber(context: Context, key: String) {
        val list = getIgnoredNumbers(context).filter { it.first != key }
        persistIgnoredNumbers(context, list)
    }

    private fun persistIgnoredNumbers(context: Context, list: List<Pair<String, String>>) {
        val arr = JSONArray()
        for ((k, label) in list) {
            arr.put(JSONObject().apply {
                put("key", k)
                put("label", label)
            })
        }
        getPrefs(context).edit().putString(KEY_IGNORED_NUMBERS, arr.toString()).apply()
    }

    fun getSkipDays(context: Context): Set<Int> {
        val prefs = getPrefs(context)
        if (!prefs.contains(KEY_SKIP_DAYS)) {
            return setOf(Calendar.SATURDAY)
        }
        val raw = prefs.getString(KEY_SKIP_DAYS, "") ?: ""
        if (raw.isBlank()) return emptySet()
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    fun setSkipDays(context: Context, days: Set<Int>) {
        val encoded = days.sorted().joinToString(",")
        getPrefs(context).edit().putString(KEY_SKIP_DAYS, encoded).apply()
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
