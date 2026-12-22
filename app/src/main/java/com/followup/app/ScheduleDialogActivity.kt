package com.followup.app

import android.app.NotificationManager
import android.content.Context
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.util.Calendar
import java.util.TimeZone

class ScheduleDialogActivity : AppCompatActivity() {

    private lateinit var etNote: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_schedule_dialog)

        val phone = intent.getStringExtra("phone") ?: ""
        val contactName = intent.getStringExtra("contact_name") ?: ""
        val notifId = intent.getIntExtra("notif_id", -1)

        if (notifId != -1) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(notifId)
        }

        etNote = findViewById(R.id.etNote)
        findViewById<TextView>(R.id.tvDialogContact).text =
            ContactHelper.formatDisplayTitle(contactName, phone)

        findViewById<Button>(R.id.btnOneDay).setOnClickListener {
            scheduleDays(phone, contactName, 1, "יום")
        }
        findViewById<Button>(R.id.btnThreeDays).setOnClickListener {
            scheduleDays(phone, contactName, 3, "3 ימים")
        }
        findViewById<Button>(R.id.btnOneWeek).setOnClickListener {
            scheduleDays(phone, contactName, 7, "שבוע")
        }
        findViewById<Button>(R.id.btnCustomTime).setOnClickListener {
            pickCustomDateTime(phone, contactName)
        }
        findViewById<Button>(R.id.btnCancel).setOnClickListener {
            finish()
        }
    }

    private fun scheduleDays(phone: String, contactName: String, days: Int, label: String) {
        val note = etNote.text?.toString()?.trim() ?: ""
        val triggerAt = FollowUpScheduler.calcDaysAtTenAm(days)
        FollowUpScheduler.schedule(this, phone, contactName, triggerAt, label, note)
        Toast.makeText(this, "נקבע פולו-אפ בעוד $label ב-10:00", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun pickCustomDateTime(phone: String, contactName: String) {
        val datePicker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("בחר תאריך לפולו-אפ")
            .setSelection(MaterialDatePicker.todayInUtcMilliseconds())
            .setPositiveButtonText("המשך לבחירת שעה")
            .setNegativeButtonText("ביטול")
            .build()

        datePicker.addOnPositiveButtonClickListener { selectionUtc ->
            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = selectionUtc
            }
            val year = utcCal.get(Calendar.YEAR)
            val month = utcCal.get(Calendar.MONTH)
            val day = utcCal.get(Calendar.DAY_OF_MONTH)

            val timePicker = MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_24H)
                .setHour(10)
                .setMinute(0)
                .setTitleText("בחר שעה")
                .setPositiveButtonText("אישור")
                .setNegativeButtonText("ביטול")
                .build()

            timePicker.addOnPositiveButtonClickListener {
                val target = Calendar.getInstance().apply {
                    set(year, month, day, timePicker.hour, timePicker.minute, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val diffMs = target.timeInMillis - System.currentTimeMillis()
                if (diffMs <= 0) {
                    Toast.makeText(this, "יש לבחור מועד עתידי", Toast.LENGTH_SHORT).show()
                    return@addOnPositiveButtonClickListener
                }
                val days = (diffMs / (24L * 60L * 60L * 1000L)).toInt()
                val label = when {
                    days <= 0 -> "זמן קצר"
                    days == 1 -> "יום"
                    else -> "$days ימים"
                }
                val note = etNote.text?.toString()?.trim() ?: ""
                FollowUpScheduler.schedule(this, phone, contactName, target.timeInMillis, label, note)
                Toast.makeText(this, "נקבע פולו-אפ מותאם אישית!", Toast.LENGTH_SHORT).show()
                finish()
            }

            timePicker.show(supportFragmentManager, "time_picker")
        }

        datePicker.show(supportFragmentManager, "date_picker")
    }
}
