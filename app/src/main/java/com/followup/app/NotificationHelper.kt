package com.followup.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import java.net.URLEncoder

object NotificationHelper {
    const val CHANNEL_POST_CALL = "post_call_channel"
    const val CHANNEL_REMINDER = "followup_reminder_channel"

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
                description = "תזכורת לשליחת הודעת וואטסאפ ללקוח"
            }

            nm.createNotificationChannel(postCall)
            nm.createNotificationChannel(reminder)
        }
    }

    fun showPostCallNotification(context: Context, phoneNumber: String) {
        ensureChannels(context)
        val notifId = (System.currentTimeMillis() % 100000).toInt()

        val dialogIntent = Intent(context, ScheduleDialogActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("phone", phoneNumber)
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
            .setContentTitle("סיימת שיחה עם $phoneNumber")
            .setContentText("בחר זמן לפולו-אפ או לחץ לבחירה מותאמת אישית")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "יום", quickActionIntent(context, phoneNumber, 1, "יום", notifId, 1))
            .addAction(0, "3 ימים", quickActionIntent(context, phoneNumber, 3, "3 ימים", notifId, 2))
            .addAction(0, "שבוע", quickActionIntent(context, phoneNumber, 7, "שבוע", notifId, 3))

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notifId, builder.build())
    }

    private fun quickActionIntent(
        context: Context,
        phoneNumber: String,
        days: Int,
        label: String,
        notifId: Int,
        reqOffset: Int
    ): PendingIntent {
        val intent = Intent(context, QuickScheduleReceiver::class.java).apply {
            putExtra("phone", phoneNumber)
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

    fun showFollowUpReminder(context: Context, id: Int, phoneNumber: String, delayLabel: String) {
        ensureChannels(context)

        val waUrl = buildWhatsAppUrl(context, phoneNumber, delayLabel)
        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            waIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("זמן לפולו-אפ! 📞")
            .setContentText("דיברת עם $phoneNumber לפני $delayLabel, אתה רוצה לעשות לו פולו אפ?")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("דיברת עם $phoneNumber לפני $delayLabel, אתה רוצה לעשות לו פולו אפ? לחץ לפתיחת וואטסאפ.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id, builder.build())
    }

    fun formatIsraeliNumberForWhatsApp(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("0") && digits.length >= 9 -> "972" + digits.substring(1)
            digits.startsWith("972") -> digits
            else -> digits
        }
    }

    private fun buildWhatsAppUrl(context: Context, phoneNumber: String, delayLabel: String): String {
        val formattedPhone = formatIsraeliNumberForWhatsApp(phoneNumber)
        val message = PrefsManager.buildWhatsAppMessage(context, delayLabel)
        return if (message.isNullOrBlank()) {
            "https://wa.me/$formattedPhone"
        } else {
            val encoded = URLEncoder.encode(message, "UTF-8")
            "https://wa.me/$formattedPhone?text=$encoded"
        }
    }
}
