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
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.textfield.TextInputLayout
import java.util.Calendar

class ScheduleDialogActivity : AppCompatActivity() {

    private lateinit var rgDialogMsgMode: RadioGroup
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

        rgDialogMsgMode = findViewById(R.id.rgDialogMsgMode)
        tilDialogCustomMsg = findViewById(R.id.tilDialogCustomMsg)
        etDialogCustomMsg = findViewById(R.id.etDialogCustomMsg)
        etNote = findViewById(R.id.etNote)

        etDialogCustomMsg.setText(PrefsManager.DEFAULT_TEMPLATE)
        rgDialogMsgMode.setOnCheckedChangeListener { _, checkedId ->
            tilDialogCustomMsg.visibility = if (checkedId == R.id.rbDialogCustom) View.VISIBLE else View.GONE
        }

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

    private fun getChosenMessage(): String {
        return if (rgDialogMsgMode.checkedRadioButtonId == R.id.rbDialogCustom) {
            etDialogCustomMsg.text?.toString()?.trim().orEmpty().ifBlank { PrefsManager.DEFAULT_TEMPLATE }
        } else {
            PrefsManager.DEFAULT_TEMPLATE
        }
    }

    private fun scheduleDays(phone: String, contactName: String, days: Int, label: String) {
        val note = etNote.text?.toString()?.trim() ?: ""
        val msg = getChosenMessage()
        val triggerAt = FollowUpScheduler.calcDaysAtTenAm(days)
        FollowUpScheduler.schedule(this, phone, contactName, triggerAt, label, note, msg)
        Toast.makeText(this, "נקבע פולו-אפ בעוד $label ב-10:00", Toast.LENGTH_SHORT).show()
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
                            Toast.makeText(this, "יש לבחור מועד עתידי", Toast.LENGTH_SHORT).show()
                            return@TimePickerDialog
                        }
                        val days = (diffMs / (24L * 60L * 60L * 1000L)).toInt()
                        val label = when {
                            days <= 0 -> "זמן קצר"
                            days == 1 -> "יום"
                            else -> "$days ימים"
                        }
                        val note = etNote.text?.toString()?.trim() ?: ""
                        val msg = getChosenMessage()
                        FollowUpScheduler.schedule(this, phone, contactName, target.timeInMillis, label, note, msg)
                        Toast.makeText(this, "נקבע פולו-אפ מותאם אישית!", Toast.LENGTH_SHORT).show()
                        finish()
                    },
                    10,
                    0,
                    true
                )
                timeDialog.setButton(DialogInterface.BUTTON_POSITIVE, "אישור", timeDialog)
                timeDialog.setButton(DialogInterface.BUTTON_NEGATIVE, "ביטול", timeDialog)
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
        dateDialog.setButton(DialogInterface.BUTTON_POSITIVE, "המשך לשעה", dateDialog)
        dateDialog.setButton(DialogInterface.BUTTON_NEGATIVE, "ביטול", dateDialog)
        dateDialog.setOnShowListener {
            dateDialog.getButton(DialogInterface.BUTTON_POSITIVE)?.setTextColor(btnColor)
            dateDialog.getButton(DialogInterface.BUTTON_NEGATIVE)?.setTextColor(btnColor)
        }
        dateDialog.show()
    }
}
