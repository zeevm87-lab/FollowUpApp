package com.followup.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ScheduledFollowUp(
    val id: Int,
    val phoneNumber: String,
    val contactName: String,
    val triggerAtMillis: Long,
    val delayLabel: String,
    val note: String
)

object PrefsManager {
    private const val PREFS_NAME = "followup_prefs"
    private const val KEY_MODE = "message_mode"
    private const val KEY_CUSTOM_MSG = "custom_message"
    private const val KEY_WA_APP = "whatsapp_app"
    private const val KEY_FOLLOWUPS = "scheduled_followups"
    private const val KEY_LAST_CALL_STATE = "last_call_state"

    const val MODE_DEFAULT = "default"
    const val MODE_CUSTOM = "custom"
    const val MODE_EMPTY = "empty"

    const val WA_REGULAR = "com.whatsapp"
    const val WA_BUSINESS = "com.whatsapp.w4b"

    const val DEFAULT_TEMPLATE = "היי, דיברנו לפני כמה ימים"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getMessageMode(context: Context): String =
        prefs(context).getString(KEY_MODE, MODE_DEFAULT) ?: MODE_DEFAULT

    fun setMessageMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_MODE, mode).apply()
    }

    fun getCustomMessage(context: Context): String =
        prefs(context).getString(KEY_CUSTOM_MSG, DEFAULT_TEMPLATE) ?: DEFAULT_TEMPLATE

    fun setCustomMessage(context: Context, msg: String) {
        prefs(context).edit().putString(KEY_CUSTOM_MSG, msg).apply()
    }

    fun getWhatsAppPackage(context: Context): String =
        prefs(context).getString(KEY_WA_APP, WA_REGULAR) ?: WA_REGULAR

    fun setWhatsAppPackage(context: Context, pkg: String) {
        prefs(context).edit().putString(KEY_WA_APP, pkg).apply()
    }

    fun getLastCallState(context: Context): String =
        prefs(context).getString(KEY_LAST_CALL_STATE, "IDLE") ?: "IDLE"

    fun setLastCallState(context: Context, state: String) {
        prefs(context).edit().putString(KEY_LAST_CALL_STATE, state).apply()
    }

    fun buildWhatsAppMessage(context: Context): String? {
        return when (getMessageMode(context)) {
            MODE_EMPTY -> null
            MODE_CUSTOM -> getCustomMessage(context)
            else -> DEFAULT_TEMPLATE
        }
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
        val raw = prefs(context).getString(KEY_FOLLOWUPS, "[]") ?: "[]"
        val arr = JSONArray(raw)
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
                    note = obj.optString("note", "")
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
            }
            arr.put(obj)
        }
        prefs(context).edit().putString(KEY_FOLLOWUPS, arr.toString()).apply()
    }
}
