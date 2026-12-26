package com.followup.app

import android.Manifest
import android.app.AlarmManager
import android.app.TimePickerDialog
import android.content.DialogInterface
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.CheckBox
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
import com.google.android.material.tabs.TabLayout
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val REQ_PERMISSIONS = 101

    private lateinit var tabLayout: TabLayout
    private lateinit var layoutRemindersTab: LinearLayout
    private lateinit var layoutSettingsTab: LinearLayout
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var tvSubtitle: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvLastCallDebug: TextView
    private lateinit var rgWhatsAppApp: RadioGroup
    private lateinit var etMinDuration: EditText
    private lateinit var etDefaultWaMessage: EditText
    private lateinit var btnDefaultReminderTime: Button
    private var selectedDefaultHour: Int = PrefsManager.DEFAULT_REMINDER_HOUR
    private var selectedDefaultMinute: Int = PrefsManager.DEFAULT_REMINDER_MINUTE
    private lateinit var btnPermissions: Button
    private lateinit var llScheduledList: LinearLayout
    private lateinit var btnManageIgnored: Button

    private lateinit var dayCheckBoxes: Map<Int, CheckBox>

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == PrefsManager.KEY_FOLLOWUPS ||
            key == PrefsManager.KEY_LAST_CALL_DEBUG ||
            key == PrefsManager.KEY_IGNORED_NUMBERS
        ) {
            runOnUiThread {
                refreshScheduledList()
                updateLastCallDebug()
                updateIgnoredButtonText()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        NotificationHelper.ensureChannels(this)

        tabLayout = findViewById(R.id.tabLayout)
        layoutRemindersTab = findViewById(R.id.layoutRemindersTab)
        layoutSettingsTab = findViewById(R.id.layoutSettingsTab)
        swipeRefresh = findViewById(R.id.swipeRefresh)
        tvSubtitle = findViewById(R.id.tvSubtitle)
        tvStatus = findViewById(R.id.tvStatus)
        tvLastCallDebug = findViewById(R.id.tvLastCallDebug)
        rgWhatsAppApp = findViewById(R.id.rgWhatsAppApp)
        etMinDuration = findViewById(R.id.etMinDuration)
        etDefaultWaMessage = findViewById(R.id.etDefaultWaMessage)
        btnDefaultReminderTime = findViewById(R.id.btnDefaultReminderTime)
        btnPermissions = findViewById(R.id.btnPermissions)
        llScheduledList = findViewById(R.id.llScheduledList)
        btnManageIgnored = findViewById(R.id.btnManageIgnored)

        dayCheckBoxes = mapOf(
            Calendar.SUNDAY to findViewById(R.id.cbSun),
            Calendar.MONDAY to findViewById(R.id.cbMon),
            Calendar.TUESDAY to findViewById(R.id.cbTue),
            Calendar.WEDNESDAY to findViewById(R.id.cbWed),
            Calendar.THURSDAY to findViewById(R.id.cbThu),
            Calendar.FRIDAY to findViewById(R.id.cbFri),
            Calendar.SATURDAY to findViewById(R.id.cbSat)
        )

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                val showReminders = (tab?.position ?: 0) == 0
                layoutRemindersTab.visibility = if (showReminders) View.VISIBLE else View.GONE
                layoutSettingsTab.visibility = if (showReminders) View.GONE else View.VISIBLE
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })

        // Open Settings tab automatically if permissions are missing
        val missingInit = requiredPermissions().any {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missingInit) {
            tabLayout.getTabAt(1)?.select()
        }

        swipeRefresh.setColorSchemeColors(ContextCompat.getColor(this, R.color.warm_primary))
        swipeRefresh.setOnRefreshListener {
            updatePermissionStatus()
            updateLastCallDebug()
            updateIgnoredButtonText()
            refreshScheduledList()
            swipeRefresh.isRefreshing = false
        }

        loadSettings()
        updatePermissionStatus()
        updateLastCallDebug()
        updateIgnoredButtonText()
        refreshScheduledList()

        btnPermissions.setOnClickListener {
            requestAllPermissions()
        }

        findViewById<Button>(R.id.btnBackgroundReliability).setOnClickListener {
            openBackgroundReliabilitySettings()
        }

        btnDefaultReminderTime.setOnClickListener {
            val btnColor = ContextCompat.getColor(this, R.color.warm_primary)
            val timeDialog = TimePickerDialog(
                this,
                android.R.style.Theme_DeviceDefault_Light_Dialog_Alert,
                { _, hour, minute ->
                    selectedDefaultHour = hour
                    selectedDefaultMinute = minute
                    btnDefaultReminderTime.text = String.format(Locale.US, "%02d:%02d", hour, minute)
                },
                selectedDefaultHour,
                selectedDefaultMinute,
                true
            )
            timeDialog.setButton(DialogInterface.BUTTON_POSITIVE, getString(R.string.btn_confirm), timeDialog)
            timeDialog.setButton(DialogInterface.BUTTON_NEGATIVE, getString(R.string.btn_cancel), timeDialog)
            timeDialog.setOnShowListener {
                timeDialog.getButton(DialogInterface.BUTTON_POSITIVE)?.setTextColor(btnColor)
                timeDialog.getButton(DialogInterface.BUTTON_NEGATIVE)?.setTextColor(btnColor)
            }
            timeDialog.show()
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

            val selectedSkipDays = dayCheckBoxes.filterValues { it.isChecked }.keys
            PrefsManager.setSkipDays(this, selectedSkipDays)

            val defaultMsg = etDefaultWaMessage.text?.toString()?.trim().orEmpty()
            PrefsManager.setDefaultTemplate(this, defaultMsg)

            PrefsManager.setDefaultReminderTime(this, selectedDefaultHour, selectedDefaultMinute)

            Toast.makeText(this, getString(R.string.toast_settings_saved), Toast.LENGTH_SHORT).show()
        }

        btnManageIgnored.setOnClickListener {
            showIgnoredNumbersDialog()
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
        updateIgnoredButtonText()
        refreshScheduledList()
    }

    private fun updateSubtitle(minSec: Int) {
        tvSubtitle.text = getString(R.string.subtitle_format, minSec)
    }

    private fun updateIgnoredButtonText() {
        val count = PrefsManager.getIgnoredNumbers(this).size
        btnManageIgnored.text = getString(R.string.btn_manage_ignored, count)
    }

    private fun showIgnoredNumbersDialog() {
        val list = PrefsManager.getIgnoredNumbers(this)
        if (list.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.ignored_dialog_title))
                .setMessage(getString(R.string.ignored_dialog_empty))
                .setPositiveButton(getString(R.string.btn_close), null)
                .show()
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 8)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.ignored_dialog_title))
            .setView(container)
            .setNegativeButton(getString(R.string.btn_close), null)
            .create()

        for ((key, label) in list) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(4, 8, 4, 8)
            }
            val tv = TextView(this).apply {
                text = label
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val btnRem = Button(this, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
                text = getString(R.string.btn_remove)
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.status_warn_text))
                setOnClickListener {
                    PrefsManager.removeIgnoredNumber(this@MainActivity, key)
                    updateIgnoredButtonText()
                    Toast.makeText(this@MainActivity, getString(R.string.ignored_removed_toast), Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    if (PrefsManager.getIgnoredNumbers(this@MainActivity).isNotEmpty()) {
                        showIgnoredNumbersDialog()
                    }
                }
            }
            row.addView(tv)
            row.addView(btnRem)
            container.addView(row)
        }

        dialog.show()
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

        val skipDays = PrefsManager.getSkipDays(this)
        for ((dayConst, cb) in dayCheckBoxes) {
            cb.isChecked = skipDays.contains(dayConst)
        }

        etDefaultWaMessage.setText(PrefsManager.getDefaultTemplate(this))

        selectedDefaultHour = PrefsManager.getDefaultReminderHour(this)
        selectedDefaultMinute = PrefsManager.getDefaultReminderMinute(this)
        btnDefaultReminderTime.text = String.format(Locale.US, "%02d:%02d", selectedDefaultHour, selectedDefaultMinute)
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
            btnPermissions.visibility = View.GONE
            CallMonitorService.start(this)
        } else {
            tvStatus.text = getString(R.string.status_missing_permissions, missing.size)
            btnPermissions.visibility = View.VISIBLE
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

    private fun dayDiffFromToday(targetMillis: Long): Int {
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val targetStart = Calendar.getInstance().apply {
            timeInMillis = targetMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        return ((targetStart - todayStart) / (24L * 60L * 60L * 1000L)).toInt()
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

        val todayItems = mutableListOf<ScheduledFollowUp>()
        val soonItems = mutableListOf<ScheduledFollowUp>()
        val nextWeekItems = mutableListOf<ScheduledFollowUp>()
        val laterItems = mutableListOf<ScheduledFollowUp>()

        for (item in list) {
            val diff = dayDiffFromToday(item.triggerAtMillis)
            when {
                diff <= 0 -> todayItems.add(item)
                diff in 1..6 -> soonItems.add(item)
                diff in 7..13 -> nextWeekItems.add(item)
                else -> laterItems.add(item)
            }
        }

        val sections = listOf(
            Pair(getString(R.string.section_today), todayItems),
            Pair(getString(R.string.section_soon), soonItems),
            Pair(getString(R.string.section_next_week), nextWeekItems),
            Pair(getString(R.string.section_later), laterItems)
        )

        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val lineColor = ContextCompat.getColor(this, R.color.ledger_line)
        val inkColor = ContextCompat.getColor(this, R.color.ledger_ink)
        val slateColor = ContextCompat.getColor(this, R.color.ledger_slate)
        val signalColor = ContextCompat.getColor(this, R.color.ledger_signal)
        val dangerColor = ContextCompat.getColor(this, R.color.ledger_danger)

        var sectionIndex = 0
        for ((title, items) in sections) {
            if (items.isEmpty()) continue

            if (sectionIndex > 0) {
                val secDivider = View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2).apply {
                        topMargin = 8
                    }
                    setBackgroundColor(lineColor)
                }
                llScheduledList.addView(secDivider)
            }
            sectionIndex++

            val header = TextView(this).apply {
                text = title
                setTextColor(signalColor)
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                setPadding(4, 18, 4, 8)
            }
            llScheduledList.addView(header)

            items.forEachIndexed { idx, item ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(4, 12, 4, 12)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { showEditFollowUpDialog(item) }
                }

                val textCol = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }

                val display = ContactHelper.formatDisplayTitle(item.contactName, item.phoneNumber)
                val tvTitle = TextView(this).apply {
                    text = display
                    setTextColor(inkColor)
                    textSize = 14.5f
                    setTypeface(null, Typeface.BOLD)
                }

                val metaText = buildString {
                    append(fmt.format(Date(item.triggerAtMillis)))
                    if (item.note.isNotBlank()) {
                        append("  —  ")
                        append(item.note)
                    }
                }
                val tvMeta = TextView(this).apply {
                    text = metaText
                    setTextColor(slateColor)
                    textSize = 12.5f
                    fontFeatureSettings = "tnum"
                    setPadding(0, 3, 0, 0)
                }

                textCol.addView(tvTitle)
                textCol.addView(tvMeta)

                val btnDel = Button(this, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
                    text = getString(R.string.btn_cancel)
                    isAllCaps = false
                    textSize = 13f
                    setTextColor(dangerColor)
                    setOnClickListener {
                        FollowUpScheduler.cancel(this@MainActivity, item.id)
                        refreshScheduledList()
                    }
                }
                row.addView(textCol)
                row.addView(btnDel)
                llScheduledList.addView(row)

                if (idx < items.lastIndex) {
                    val rowDivider = View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
                        setBackgroundColor(lineColor)
                    }
                    llScheduledList.addView(rowDivider)
                }
            }
        }
    }
}
