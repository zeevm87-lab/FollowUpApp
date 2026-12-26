package com.followup.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import java.net.URLEncoder

object NotificationHelper {
    const val CHANNEL_POST_CALL = "post_call_channel"
    const val CHANNEL_REMINDER = "followup_reminder_channel"
    const val CHANNEL_SERVICE = "call_monitor_service_channel"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val postCall = NotificationChannel(
                CHANNEL_POST_CALL,
                context.getString(R.string.ch_post_call_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.ch_post_call_desc)
            }

            val reminder = NotificationChannel(
                CHANNEL_REMINDER,
                context.getString(R.string.ch_reminder_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.ch_reminder_desc)
            }

            val serviceCh = NotificationChannel(
                CHANNEL_SERVICE,
                context.getString(R.string.ch_service_name),
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = context.getString(R.string.ch_service_desc)
                setShowBadge(false)
            }

            nm.createNotificationChannel(postCall)
            nm.createNotificationChannel(reminder)
            nm.createNotificationChannel(serviceCh)
        }
    }

    fun buildServiceNotification(context: Context): android.app.Notification {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.service_notif_title))
            .setContentText(context.getString(R.string.service_notif_text))
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pi)
            .build()
    }

    fun showPostCallNotification(context: Context, phoneNumber: String, contactName: String) {
        ensureChannels(context)
        val notifId = (System.currentTimeMillis() % 100000).toInt()
        val display = ContactHelper.formatDisplayTitle(contactName, phoneNumber)

        val dialogIntent = Intent(context, ScheduleDialogActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("phone", phoneNumber)
            putExtra("contact_name", contactName)
            putExtra("notif_id", notifId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            dialogIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_POST_CALL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.post_call_title, display))
            .setContentText(context.getString(R.string.post_call_text, PrefsManager.getFormattedDefaultTime(context)))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(
                0,
                context.getString(R.string.action_tomorrow),
                quickActionIntent(context, phoneNumber, contactName, 1, context.getString(R.string.delay_one_day), notifId, 1)
            )
            .addAction(
                0,
                context.getString(R.string.action_three_days),
                quickActionIntent(context, phoneNumber, contactName, 3, context.getString(R.string.delay_three_days), notifId, 2)
            )
            .addAction(
                0,
                context.getString(R.string.action_one_week),
                quickActionIntent(context, phoneNumber, contactName, 7, context.getString(R.string.delay_one_week), notifId, 3)
            )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notifId, builder.build())
    }

    private fun quickActionIntent(
        context: Context,
        phoneNumber: String,
        contactName: String,
        days: Int,
        label: String,
        notifId: Int,
        reqOffset: Int
    ): PendingIntent {
        val intent = Intent(context, QuickScheduleReceiver::class.java).apply {
            putExtra("phone", phoneNumber)
            putExtra("contact_name", contactName)
            putExtra("days", days)
            putExtra("label", label)
            putExtra("notif_id", notifId)
        }
        return PendingIntent.getBroadcast(
            context,
            notifId * 10 + reqOffset,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showFollowUpReminder(
        context: Context,
        id: Int,
        phoneNumber: String,
        contactName: String,
        delayLabel: String,
        note: String,
        message: String
    ) {
        ensureChannels(context)

        val waUrl = buildWhatsAppUrl(context, phoneNumber, message)
        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            val preferredPkg = PrefsManager.getWhatsAppPackage(context)
            if (isPackageInstalled(context, preferredPkg)) {
                setPackage(preferredPkg)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            waIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val display = ContactHelper.formatDisplayTitle(contactName, phoneNumber)
        val baseBody = if (delayLabel.isNotBlank()) {
            context.getString(R.string.reminder_body_with_delay, display, delayLabel)
        } else {
            context.getString(R.string.reminder_body_no_delay, display)
        }
        val body = if (note.isNotBlank()) {
            baseBody + "\n" + context.getString(R.string.reminder_note_prefix, note)
        } else {
            baseBody
        }

        val contentText = if (note.isNotBlank()) {
            context.getString(R.string.reminder_note_prefix, note)
        } else {
            context.getString(R.string.reminder_tap_whatsapp)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.reminder_title, display))
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id, builder.build())
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun formatIsraeliNumberForWhatsApp(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("0") && digits.length >= 9 -> "972" + digits.substring(1)
            digits.startsWith("972") -> digits
            else -> digits
        }
    }

    private fun buildWhatsAppUrl(context: Context, phoneNumber: String, message: String): String {
        val formattedPhone = formatIsraeliNumberForWhatsApp(phoneNumber)
        val finalMsg = message.ifBlank { PrefsManager.getDefaultTemplate(context) }
        val encoded = URLEncoder.encode(finalMsg, "UTF-8")
        return "https://wa.me/$formattedPhone?text=$encoded"
    }
}
