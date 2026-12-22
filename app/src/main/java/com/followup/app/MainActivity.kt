package com.followup.app

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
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
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.textfield.TextInputLayout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val REQ_PERMISSIONS = 101

    private lateinit var tvStatus: TextView
    private lateinit var rgMessageMode: RadioGroup
    private lateinit var tilCustomMessage: TextInputLayout
    private lateinit var etCustomMessage: EditText
    private lateinit var rgWhatsAppApp: RadioGroup
    private lateinit var llScheduledList: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        NotificationHelper.ensureChannels(this)

        tvStatus = findViewById(R.id.tvStatus)
        rgMessageMode = findViewById(R.id.rgMessageMode)
        tilCustomMessage = findViewById(R.id.tilCustomMessage)
        etCustomMessage = findViewById(R.id.etCustomMessage)
        rgWhatsAppApp = findViewById(R.id.rgWhatsAppApp)
        llScheduledList = findViewById(R.id.llScheduledList)

        loadSettings()
        updatePermissionStatus()
        refreshScheduledList()

        findViewById<Button>(R.id.btnPermissions).setOnClickListener {
            requestAllPermissions()
        }

        findViewById<Button>(R.id.btnBackgroundReliability).setOnClickListener {
            openBackgroundReliabilitySettings()
        }

        rgMessageMode.setOnCheckedChangeListener { _, checkedId ->
            tilCustomMessage.visibility = if (checkedId == R.id.rbCustom) View.VISIBLE else View.GONE
        }

        findViewById<Button>(R.id.btnSaveSettings).setOnClickListener {
            val mode = when (rgMessageMode.checkedRadioButtonId) {
                R.id.rbCustom -> PrefsManager.MODE_CUSTOM
                R.id.rbEmpty -> PrefsManager.MODE_EMPTY
                else -> PrefsManager.MODE_DEFAULT
            }
            PrefsManager.setMessageMode(this, mode)
            PrefsManager.setCustomMessage(this, etCustomMessage.text?.toString() ?: "")

            val waPkg = if (rgWhatsAppApp.checkedRadioButtonId == R.id.rbWaBusiness) {
                PrefsManager.WA_BUSINESS
            } else {
                PrefsManager.WA_REGULAR
            }
            PrefsManager.setWhatsAppPackage(this, waPkg)

            Toast.makeText(this, "ההגדרות נשמרו", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnTestNotification).setOnClickListener {
            NotificationHelper.showPostCallNotification(this, "0501234567", "לקוח לדוגמה")
            Toast.makeText(this, "הוקפצה התראת בדיקה!", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
        refreshScheduledList()
    }

    private fun openBackgroundReliabilitySettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
                Toast.makeText(this, "אשר התראות מדויקות ולחץ שוב להחרגת סוללה", Toast.LENGTH_LONG).show()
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
            Toast.makeText(this, "האפליקציה כבר מוחרגת מסוללה ומאושרת להתראות מדויקות!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadSettings() {
        when (PrefsManager.getMessageMode(this)) {
            PrefsManager.MODE_CUSTOM -> {
                rgMessageMode.check(R.id.rbCustom)
                tilCustomMessage.visibility = View.VISIBLE
            }
            PrefsManager.MODE_EMPTY -> {
                rgMessageMode.check(R.id.rbEmpty)
                tilCustomMessage.visibility = View.GONE
            }
            else -> {
                rgMessageMode.check(R.id.rbDefault)
                tilCustomMessage.visibility = View.GONE
            }
        }
        etCustomMessage.setText(PrefsManager.getCustomMessage(this))

        if (PrefsManager.getWhatsAppPackage(this) == PrefsManager.WA_BUSINESS) {
            rgWhatsAppApp.check(R.id.rbWaBusiness)
        } else {
            rgWhatsAppApp.check(R.id.rbWaRegular)
        }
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
            tvStatus.text = "הכל מוכן! האפליקציה פעילה ברקע."
        } else {
            tvStatus.text = "חסרות ${missing.size} הרשאות כדי לזהות שיחות ואנשי קשר."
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

    private fun refreshScheduledList() {
        llScheduledList.removeAllViews()
        val list = PrefsManager.getFollowUps(this)
        if (list.isEmpty()) {
            val tv = TextView(this).apply {
                text = "אין כרגע תזכורות פולו-אפ מתוכננות."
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
                setPadding(4, 10, 4, 10)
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
                text = "בטל"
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
