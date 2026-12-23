package com.followup.app

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val REQ_PERMISSIONS = 101

    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var tvSubtitle: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvLastCallDebug: TextView
    private lateinit var rgWhatsAppApp: RadioGroup
    private lateinit var etMinDuration: EditText
    private lateinit var llScheduledList: LinearLayout

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == PrefsManager.KEY_FOLLOWUPS || key == PrefsManager.KEY_LAST_CALL_DEBUG) {
            runOnUiThread {
                refreshScheduledList()
                updateLastCallDebug()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        NotificationHelper.ensureChannels(this)

        swipeRefresh = findViewById(R.id.swipeRefresh)
        tvSubtitle = findViewById(R.id.tvSubtitle)
        tvStatus = findViewById(R.id.tvStatus)
        tvLastCallDebug = findViewById(R.id.tvLastCallDebug)
        rgWhatsAppApp = findViewById(R.id.rgWhatsAppApp)
        etMinDuration = findViewById(R.id.etMinDuration)
        llScheduledList = findViewById(R.id.llScheduledList)

        swipeRefresh.setColorSchemeColors(ContextCompat.getColor(this, R.color.warm_primary))
        swipeRefresh.setOnRefreshListener {
            updatePermissionStatus()
            updateLastCallDebug()
            refreshScheduledList()
            swipeRefresh.isRefreshing = false
        }

        loadSettings()
        updatePermissionStatus()
        updateLastCallDebug()
        refreshScheduledList()

        findViewById<Button>(R.id.btnPermissions).setOnClickListener {
            requestAllPermissions()
        }

        findViewById<Button>(R.id.btnBackgroundReliability).setOnClickListener {
            openBackgroundReliabilitySettings()
        }

        findViewById<Button>(R.id.btnSaveSettings).setOnClickListener {
            val waPkg = if (rgWhatsAppApp.checkedRadioButtonId == R.id.rbWaBusiness) {
                PrefsManager.WA_BUSINESS
            } else {
                PrefsManager.WA_REGULAR
            }
            PrefsManager.setWhatsAppPackage(this, waPkg)

            val sec = etMinDuration.text?.toString()?.trim()?.toIntOrNull()
                ?: PrefsManager.DEFAULT_MIN_DURATION_SEC
            PrefsManager.setMinCallDurationSeconds(this, sec)
            updateSubtitle(sec)

            Toast.makeText(this, getString(R.string.toast_settings_saved), Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnTestNotification).setOnClickListener {
            NotificationHelper.showPostCallNotification(
                this,
                "0501234567",
                getString(R.string.sample_contact_name)
            )
            Toast.makeText(this, getString(R.string.toast_test_sent), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onStart() {
        super.onStart()
        PrefsManager.getPrefs(this).registerOnSharedPreferenceChangeListener(prefsListener)
    }

    override fun onStop() {
        super.onStop()
        PrefsManager.getPrefs(this).unregisterOnSharedPreferenceChangeListener(prefsListener)
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
        updateLastCallDebug()
        refreshScheduledList()
    }

    private fun updateSubtitle(minSec: Int) {
        tvSubtitle.text = getString(R.string.subtitle_format, minSec)
    }

    private fun updateLastCallDebug() {
        val info = PrefsManager.getLastCallDebug(this)
        if (info.isBlank()) {
            tvLastCallDebug.visibility = View.GONE
        } else {
            tvLastCallDebug.text = info
            tvLastCallDebug.visibility = View.VISIBLE
        }
    }

    private fun openBackgroundReliabilitySettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
                Toast.makeText(this, getString(R.string.toast_exact_alarm_hint), Toast.LENGTH_LONG).show()
                return
            }
        }

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            try {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        } else {
            Toast.makeText(this, getString(R.string.toast_already_exempt), Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadSettings() {
        if (PrefsManager.getWhatsAppPackage(this) == PrefsManager.WA_BUSINESS) {
            rgWhatsAppApp.check(R.id.rbWaBusiness)
        } else {
            rgWhatsAppApp.check(R.id.rbWaRegular)
        }

        val minSec = PrefsManager.getMinCallDurationSeconds(this)
        etMinDuration.setText(minSec.toString())
        updateSubtitle(minSec)
    }

    private fun requiredPermissions(): List<String> {
        val list = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_CONTACTS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return list
    }

    private fun updatePermissionStatus() {
        val missing = requiredPermissions().filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            tvStatus.text = getString(R.string.status_ready)
            CallMonitorService.start(this)
        } else {
            tvStatus.text = getString(R.string.status_missing_permissions, missing.size)
        }
    }

    private fun requestAllPermissions() {
        ActivityCompat.requestPermissions(this, requiredPermissions().toTypedArray(), REQ_PERMISSIONS)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        updatePermissionStatus()
    }

    private fun showEditFollowUpDialog(item: ScheduledFollowUp) {
        val display = ContactHelper.formatDisplayTitle(item.contactName, item.phoneNumber)
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }

        val tvTime = TextView(this).apply {
            text = getString(R.string.edit_reminder_time, fmt.format(Date(item.triggerAtMillis)))
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_secondary))
            setPadding(0, 0, 0, 20)
        }

        val tvNoteLabel = TextView(this).apply {
            text = getString(R.string.edit_note_label)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
        }
        val etEditNote = EditText(this).apply {
            setText(item.note)
            hint = getString(R.string.edit_note_hint)
        }

        val tvMsgLabel = TextView(this).apply {
            text = getString(R.string.edit_msg_label)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
            setPadding(0, 20, 0, 0)
        }
        val etEditMsg = EditText(this).apply {
            setText(item.message)
            hint = PrefsManager.getDefaultTemplate(this@MainActivity)
        }

        container.addView(tvTime)
        container.addView(tvNoteLabel)
        container.addView(etEditNote)
        container.addView(tvMsgLabel)
        container.addView(etEditMsg)

        AlertDialog.Builder(this)
            .setTitle(display)
            .setView(container)
            .setPositiveButton(getString(R.string.btn_save)) { _, _ ->
                val defaultTpl = PrefsManager.getDefaultTemplate(this)
                val updated = item.copy(
                    note = etEditNote.text?.toString()?.trim() ?: "",
                    message = etEditMsg.text?.toString()?.trim().orEmpty().ifBlank { defaultTpl }
                )
                FollowUpScheduler.update(this, updated)
                refreshScheduledList()
                Toast.makeText(this, getString(R.string.toast_reminder_updated), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(getString(R.string.btn_close), null)
            .show()
    }

    private fun refreshScheduledList() {
        llScheduledList.removeAllViews()
        val list = PrefsManager.getFollowUps(this)
        if (list.isEmpty()) {
            val tv = TextView(this).apply {
                text = getString(R.string.no_scheduled_reminders)
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_secondary))
                setPadding(4, 8, 4, 8)
            }
            llScheduledList.addView(tv)
            return
        }

        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        for (item in list) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(8, 12, 8, 12)
                isClickable = true
                isFocusable = true
                setOnClickListener { showEditFollowUpDialog(item) }
            }
            val display = ContactHelper.formatDisplayTitle(item.contactName, item.phoneNumber)
            val infoText = buildString {
                append(display)
                append("\n")
                append(fmt.format(Date(item.triggerAtMillis)))
                if (item.note.isNotBlank()) {
                    append(" • ")
                    append(item.note)
                }
            }
            val tv = TextView(this).apply {
                text = infoText
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val btnDel = Button(this, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
                text = getString(R.string.btn_cancel)
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.status_warn_text))
                setOnClickListener {
                    FollowUpScheduler.cancel(this@MainActivity, item.id)
                    refreshScheduledList()
                }
            }
            row.addView(tv)
            row.addView(btnDel)
            llScheduledList.addView(row)
        }
    }
}
