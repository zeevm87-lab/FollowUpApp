package com.followup.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val REQ_PERMISSIONS = 101

    private lateinit var tvStatus: TextView
    private lateinit var rgMessageMode: RadioGroup
    private lateinit var etCustomMessage: EditText
    private lateinit var llScheduledList: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        NotificationHelper.ensureChannels(this)

        tvStatus = findViewById(R.id.tvStatus)
        rgMessageMode = findViewById(R.id.rgMessageMode)
        etCustomMessage = findViewById(R.id.etCustomMessage)
        llScheduledList = findViewById(R.id.llScheduledList)

        loadSettings()
        updatePermissionStatus()
        refreshScheduledList()

        findViewById<Button>(R.id.btnPermissions).setOnClickListener {
            requestAllPermissions()
        }

        rgMessageMode.setOnCheckedChangeListener { _, checkedId ->
            etCustomMessage.visibility = if (checkedId == R.id.rbCustom) View.VISIBLE else View.GONE
        }

        findViewById<Button>(R.id.btnSaveSettings).setOnClickListener {
            val mode = when (rgMessageMode.checkedRadioButtonId) {
                R.id.rbCustom -> PrefsManager.MODE_CUSTOM
                R.id.rbEmpty -> PrefsManager.MODE_EMPTY
                else -> PrefsManager.MODE_DEFAULT
            }
            PrefsManager.setMessageMode(this, mode)
            PrefsManager.setCustomMessage(this, etCustomMessage.text.toString())
            Toast.makeText(this, "ההגדרות נשמרו", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnTestNotification).setOnClickListener {
            NotificationHelper.showPostCallNotification(this, "0501234567")
            Toast.makeText(this, "הוקפצה התראת בדיקה!", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
        refreshScheduledList()
    }

    private fun loadSettings() {
        val mode = PrefsManager.getMessageMode(this)
        when (mode) {
            PrefsManager.MODE_CUSTOM -> {
                rgMessageMode.check(R.id.rbCustom)
                etCustomMessage.visibility = View.VISIBLE
            }
            PrefsManager.MODE_EMPTY -> {
                rgMessageMode.check(R.id.rbEmpty)
                etCustomMessage.visibility = View.GONE
            }
            else -> {
                rgMessageMode.check(R.id.rbDefault)
                etCustomMessage.visibility = View.GONE
            }
        }
        etCustomMessage.setText(PrefsManager.getCustomMessage(this))
    }

    private fun requiredPermissions(): List<String> {
        val list = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG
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
            tvStatus.text = "סטטוס: כל ההרשאות מאושרות! האפליקציה פעילה ברקע."
        } else {
            tvStatus.text = "סטטוס: חסרות ${missing.size} הרשאות. לחץ על הכפתור למטה כדי לאשר."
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
                setPadding(8, 8, 8, 8)
            }
            llScheduledList.addView(tv)
            return
        }

        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        for (item in list) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(8, 12, 8, 12)
            }
            val tv = TextView(this).apply {
                text = "${item.phoneNumber}  |  ${fmt.format(Date(item.triggerAtMillis))}"
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val btnDel = Button(this).apply {
                text = "בטל"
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
