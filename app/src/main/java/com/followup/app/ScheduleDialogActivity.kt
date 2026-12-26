package com.followup.app

import android.app.DatePickerDialog
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.textfield.TextInputLayout
import java.util.Calendar

class ScheduleDialogActivity : AppCompatActivity() {

    private lateinit var cbCustomMsg: CheckBox
    private lateinit var tilDialogCustomMsg: TextInputLayout
    private lateinit var etDialogCustomMsg: EditText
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

        cbCustomMsg = findViewById(R.id.cbCustomMsg)
        tilDialogCustomMsg = findViewById(R.id.tilDialogCustomMsg)
        etDialogCustomMsg = findViewById(R.id.etDialogCustomMsg)
        etNote = findViewById(R.id.etNote)

        cbCustomMsg.setOnCheckedChangeListener { _, isChecked ->
            tilDialogCustomMsg.visibility = if (isChecked) View.VISIBLE else View.GONE
        }

        val displayTitle = ContactHelper.formatDisplayTitle(contactName, phone)
        findViewById<TextView>(R.id.tvDialogContact).text = displayTitle

        val defaultTime = PrefsManager.getFormattedDefaultTime(this)
        val btnOneDay = findViewById<Button>(R.id.btnOneDay)
        val btnThreeDays = findViewById<Button>(R.id.btnThreeDays)
        val btnOneWeek = findViewById<Button>(R.id.btnOneWeek)

        btnOneDay.text = getString(R.string.btn_one_day, defaultTime)
        btnThreeDays.text = getString(R.string.btn_three_days, defaultTime)
        btnOneWeek.text = getString(R.string.btn_one_week, defaultTime)

        btnOneDay.setOnClickListener {
            scheduleDays(phone, contactName, 1, getString(R.string.delay_one_day))
        }
        btnThreeDays.setOnClickListener {
            scheduleDays(phone, contactName, 3, getString(R.string.delay_three_days))
        }
        btnOneWeek.setOnClickListener {
            scheduleDays(phone, contactName, 7, getString(R.string.delay_one_week))
        }
        findViewById<Button>(R.id.btnCustomTime).setOnClickListener {
            pickCustomDateTime(phone, contactName)
        }
        findViewById<Button>(R.id.btnIgnoreNumber).setOnClickListener {
            PrefsManager.addIgnoredNumber(this, phone, displayTitle)
            Toast.makeText(this, getString(R.string.toast_number_ignored), Toast.LENGTH_SHORT).show()
            finish()
        }
        findViewById<Button>(R.id.btnCancel).setOnClickListener {
            finish()
        }
    }

    private fun getChosenMessage(): String {
        val defaultTpl = PrefsManager.getDefaultTemplate(this)
        return if (cbCustomMsg.isChecked) {
            etDialogCustomMsg.text?.toString()?.trim().orEmpty().ifBlank { defaultTpl }
        } else {
            defaultTpl
        }
    }

    private fun scheduleDays(phone: String, contactName: String, days: Int, label: String) {
        val note = etNote.text?.toString()?.trim() ?: ""
        val msg = getChosenMessage()
        val triggerAt = FollowUpScheduler.calcDaysAtTenAm(this, days)
        FollowUpScheduler.schedule(this, phone, contactName, triggerAt, label, note, msg)
        Toast.makeText(this, getString(R.string.toast_scheduled_days, label, PrefsManager.getFormattedDefaultTime(this)), Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun pickCustomDateTime(phone: String, contactName: String) {
        val cal = Calendar.getInstance()
        val btnColor = ContextCompat.getColor(this, R.color.warm_primary)

        val dateDialog = DatePickerDialog(
            this,
            android.R.style.Theme_DeviceDefault_Light_Dialog_Alert,
            { _, year, month, day ->
                val timeDialog = TimePickerDialog(
                    this,
                    android.R.style.Theme_DeviceDefault_Light_Dialog_Alert,
                    { _, hour, minute ->
                        val target = Calendar.getInstance().apply {
                            set(year, month, day, hour, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        val diffMs = target.timeInMillis - System.currentTimeMillis()
                        if (diffMs <= 0) {
                            Toast.makeText(this, getString(R.string.toast_pick_future), Toast.LENGTH_SHORT).show()
                            return@TimePickerDialog
                        }
                        val days = (diffMs / (24L * 60L * 60L * 1000L)).toInt()
                        val label = when {
                            days <= 0 -> getString(R.string.delay_short)
                            days == 1 -> getString(R.string.delay_one_day)
                            else -> getString(R.string.delay_days_format, days)
                        }
                        val note = etNote.text?.toString()?.trim() ?: ""
                        val msg = getChosenMessage()
                        FollowUpScheduler.schedule(this, phone, contactName, target.timeInMillis, label, note, msg)
                        Toast.makeText(this, getString(R.string.toast_scheduled_custom), Toast.LENGTH_SHORT).show()
                        finish()
                    },
                    PrefsManager.getDefaultReminderHour(this),
                    PrefsManager.getDefaultReminderMinute(this),
                    true
                )
                timeDialog.setButton(DialogInterface.BUTTON_POSITIVE, getString(R.string.btn_confirm), timeDialog)
                timeDialog.setButton(DialogInterface.BUTTON_NEGATIVE, getString(R.string.btn_cancel), timeDialog)
                timeDialog.setOnShowListener {
                    timeDialog.getButton(DialogInterface.BUTTON_POSITIVE)?.setTextColor(btnColor)
                    timeDialog.getButton(DialogInterface.BUTTON_NEGATIVE)?.setTextColor(btnColor)
                }
                timeDialog.show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        )

        dateDialog.datePicker.minDate = System.currentTimeMillis() - 1000
        dateDialog.setButton(DialogInterface.BUTTON_POSITIVE, getString(R.string.btn_next_time), dateDialog)
        dateDialog.setButton(DialogInterface.BUTTON_NEGATIVE, getString(R.string.btn_cancel), dateDialog)
        dateDialog.setOnShowListener {
            dateDialog.getButton(DialogInterface.BUTTON_POSITIVE)?.setTextColor(btnColor)
            dateDialog.getButton(DialogInterface.BUTTON_NEGATIVE)?.setTextColor(btnColor)
        }
        dateDialog.show()
    }
}
