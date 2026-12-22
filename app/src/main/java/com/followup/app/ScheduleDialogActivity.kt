package com.followup.app

import android.app.DatePickerDialog
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Context
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

class ScheduleDialogActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_schedule_dialog)

        val phone = intent.getStringExtra("phone") ?: ""
        val notifId = intent.getIntExtra("notif_id", -1)

        if (notifId != -1) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(notifId)
        }

        findViewById<TextView>(R.id.tvDialogPhone).text = "מספר: $phone"

        findViewById<Button>(R.id.btnOneDay).setOnClickListener {
            scheduleDays(phone, 1, "יום")
        }
        findViewById<Button>(R.id.btnThreeDays).setOnClickListener {
            scheduleDays(phone, 3, "3 ימים")
        }
        findViewById<Button>(R.id.btnOneWeek).setOnClickListener {
            scheduleDays(phone, 7, "שבוע")
        }
        findViewById<Button>(R.id.btnCustomTime).setOnClickListener {
            pickCustomDateTime(phone)
        }
        findViewById<Button>(R.id.btnCancel).setOnClickListener {
            finish()
        }
    }

    private fun scheduleDays(phone: String, days: Int, label: String) {
        val triggerAt = System.currentTimeMillis() + days * 24L * 60L * 60L * 1000L
        FollowUpScheduler.schedule(this, phone, triggerAt, label)
        Toast.makeText(this, "נקבע פולו-אפ בעוד $label", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun pickCustomDateTime(phone: String) {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, year, month, day ->
                TimePickerDialog(
                    this,
                    { _, hour, minute ->
                        val target = Calendar.getInstance().apply {
                            set(year, month, day, hour, minute, 0)
                        }
                        val diffMs = target.timeInMillis - System.currentTimeMillis()
                        if (diffMs <= 0) {
                            Toast.makeText(this, "יש לבחור מועד עתידי", Toast.LENGTH_SHORT).show()
                            return@TimePickerDialog
                        }
                        val days = (diffMs / (24L * 60L * 60L * 1000L)).toInt()
                        val label = when {
                            days <= 0 -> "זמן קצר"
                            days == 1 -> "יום"
                            else -> "$days ימים"
                        }
                        FollowUpScheduler.schedule(this, phone, target.timeInMillis, label)
                        Toast.makeText(this, "נקבע פולו-אפ מותאם אישית!", Toast.LENGTH_SHORT).show()
                        finish()
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    true
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }
}
