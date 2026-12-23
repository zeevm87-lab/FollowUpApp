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
                "סיום שיחה - פולו-אפ",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "התראה מהירה בסיום שיחה לקביעת פולו-אפ"
            }

            val reminder = NotificationChannel(
                CHANNEL_REMINDER,
                "תזכורות פולו-אפ",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "תזכורת לשליחת הודעת Whatsapp"
            }

            val serviceCh = NotificationChannel(
                CHANNEL_SERVICE,
                "שירות פעיל ברקע",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "שומר על זיהוי שיחות פעיל גם כשהאפליקציה סגורה"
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
            .setContentTitle("פולו אפ ל-Whatsapp פעיל ברקע")
            .setContentText("ממתין לסיום שיחה")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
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
            .setContentTitle("פולו-אפ עם $display")
            .setContentText("בחר זמן (10:00) או לחץ להתאמת הודעה והערה")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "מחר", quickActionIntent(context, phoneNumber, contactName, 1, "יום", notifId, 1))
            .addAction(0, "3 ימים", quickActionIntent(context, phoneNumber, contactName, 3, "3 ימים", notifId, 2))
            .addAction(0, "שבוע", quickActionIntent(context, phoneNumber, contactName, 7, "שבוע", notifId, 3))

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

        val waUrl = buildWhatsAppUrl(phoneNumber, message)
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
        val body = buildString {
            append("דיברת עם $display")
            if (delayLabel.isNotBlank()) append(" לפני $delayLabel")
            append(". לחץ לפתיחת Whatsapp.")
            if (note.isNotBlank()) append("\nהערה: $note")
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("זמן לפולו-אפ: $display")
            .setContentText(if (note.isNotBlank()) "הערה: $note" else "לחץ לפתיחת ה-Whatsapp")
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

    private fun buildWhatsAppUrl(phoneNumber: String, message: String): String {
        val formattedPhone = formatIsraeliNumberForWhatsApp(phoneNumber)
        val finalMsg = message.ifBlank { PrefsManager.DEFAULT_TEMPLATE }
        val encoded = URLEncoder.encode(finalMsg, "UTF-8")
        return "https://wa.me/$formattedPhone?text=$encoded"
    }
}
