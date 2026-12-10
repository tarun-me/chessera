package com.example.chessera

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Random

/**
 * Schedules and delivers two daily playful chess reminders (11:00 AM and 7:30 PM)
 * using Chessera's custom bundled notification chime (`res/raw/chessera_notify_chime.mp3`).
 */
object ChesseraPlayReminderScheduler {

    const val CHANNEL_ID = "chessera_daily_chess_reminder_v1"
    const val ACTION_FIRE_PLAY_REMINDER = "io.github.tarunme.chessera.ACTION_FIRE_PLAY_REMINDER"
    const val EXTRA_SLOT_INDEX = "reminder_slot_index"

    private const val PREFS_REMINDERS = "chessera_play_reminders_prefs"
    private const val KEY_LAST_MESSAGE_INDEX = "last_message_index"

    private const val REQ_CODE_MORNING = 4101
    private const val REQ_CODE_EVENING = 4102
    private const val NOTIF_ID_MORNING = 5101
    private const val NOTIF_ID_EVENING = 5102

    private val random = Random()

    private val playfulPrompts: List<Pair<String, String>> = listOf(
        "Your King is getting lonely 👑" to "The board misses you! Drop in for a quick 5-minute checkmate?",
        "Your pawns are plotting a rebellion ♟️" to "Move them before they promote themselves without you!",
        "Stockfish thinks it can beat you today 😏" to "Prove it wrong — one quick match is all it takes!",
        "A Knight walks onto f3... ♞" to "Finish the move on the board! Your pieces are warmed up and ready.",
        "Quick brain boost? 🧠✨" to "Nothing sharpens the mind like a sneaky fork or back-rank mate.",
        "Your Queen is waiting for orders ♛" to "Unleash her on the board — 3D & 2D chess is one tap away!",
        "Checkmate o'clock! ⏰♟️" to "Take a mini break and crush a quick game in Chessera.",
        "Opening theory won't practice itself 😉" to "e4, d4, or something wild? Come play a quick round!",
        "Your winning streak wants a sequel 🔥" to "Jump back into Chessera and defend your throne!",
        "One move away from brilliance ✨" to "Hop in for a quick match and find today's best move!",
        "Your Rook is stuck in the corner ♜" to "Come castle your King and set the Rook free!",
        "Bored? Outsmart a chess bot 🤖♟️" to "Pick your favorite engine or challenge a friend right now.",
        "Your board is set and ready 🪵✨" to "Fresh wooden squares, crisp pieces — just missing your first move!",
        "Time for a cheeky sacrifice? 😎" to "Queen sac or clean endgame — come play a quick game!"
    )

    @JvmStatic
    fun customNotificationSoundUri(context: Context): Uri {
        return Uri.parse(
            "${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${R.raw.chessera_notify_chime}"
        )
    }

    @JvmStatic
    fun ensureChannelCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val soundUri = customNotificationSoundUri(context)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Daily Chess Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Twice-daily playful reminders to play a quick chess match"
            enableVibration(true)
            setSound(soundUri, audioAttrs)
        }
        nm.createNotificationChannel(channel)
    }

    /**
     * Schedules both daily reminder slots (Slot 0 = 11:00 AM, Slot 1 = 7:30 PM).
     * Safe to call repeatedly on app launch, boot, and app update.
     */
    @JvmStatic
    fun ensureScheduled(context: Context) {
        val appCtx = context.applicationContext
        ensureChannelCreated(appCtx)
        scheduleSlot(appCtx, slotIndex = 0, hour24 = 11, minute = 0, requestCode = REQ_CODE_MORNING)
        scheduleSlot(appCtx, slotIndex = 1, hour24 = 19, minute = 30, requestCode = REQ_CODE_EVENING)
    }

    internal fun scheduleNextOccurrenceForSlot(context: Context, slotIndex: Int) {
        val appCtx = context.applicationContext
        if (slotIndex == 0) {
            scheduleSlot(appCtx, slotIndex = 0, hour24 = 11, minute = 0, requestCode = REQ_CODE_MORNING, forceTomorrow = true)
        } else {
            scheduleSlot(appCtx, slotIndex = 1, hour24 = 19, minute = 30, requestCode = REQ_CODE_EVENING, forceTomorrow = true)
        }
    }

    private fun scheduleSlot(
        context: Context,
        slotIndex: Int,
        hour24: Int,
        minute: Int,
        requestCode: Int,
        forceTomorrow: Boolean = false
    ) {
        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour24)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (forceTomorrow || !after(now)) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }

            val intent = Intent(context, ChesseraPlayReminderReceiver::class.java).apply {
                action = ACTION_FIRE_PLAY_REMINDER
                putExtra(EXTRA_SLOT_INDEX, slotIndex)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            am.cancel(pendingIntent)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pendingIntent)
            } else {
                am.set(AlarmManager.RTC_WAKEUP, target.timeInMillis, pendingIntent)
            }
        } catch (_: Exception) {
        }
    }

    internal fun postPlayfulReminderNotification(context: Context, slotIndex: Int) {
        val appCtx = context.applicationContext
        ensureChannelCreated(appCtx)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appCtx,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val prefs = appCtx.getSharedPreferences(PREFS_REMINDERS, Context.MODE_PRIVATE)
        val lastIdx = prefs.getInt(KEY_LAST_MESSAGE_INDEX, -1)
        var pickedIdx = random.nextInt(playfulPrompts.size)
        if (pickedIdx == lastIdx && playfulPrompts.size > 1) {
            pickedIdx = (pickedIdx + 1 + random.nextInt(playfulPrompts.size - 1)) % playfulPrompts.size
        }
        prefs.edit().putInt(KEY_LAST_MESSAGE_INDEX, pickedIdx).apply()

        val (title, body) = playfulPrompts[pickedIdx]
        val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            appCtx,
            if (slotIndex == 0) NOTIF_ID_MORNING else NOTIF_ID_EVENING,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appCtx, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setSound(customNotificationSoundUri(appCtx))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(appCtx).notify(
                if (slotIndex == 0) NOTIF_ID_MORNING else NOTIF_ID_EVENING,
                notification
            )
        } catch (_: SecurityException) {
        }
    }
}

class ChesseraPlayReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                ChesseraPlayReminderScheduler.ensureScheduled(context)
            }
            ChesseraPlayReminderScheduler.ACTION_FIRE_PLAY_REMINDER -> {
                val slot = intent.getIntExtra(ChesseraPlayReminderScheduler.EXTRA_SLOT_INDEX, 0)
                ChesseraPlayReminderScheduler.postPlayfulReminderNotification(context, slot)
                ChesseraPlayReminderScheduler.scheduleNextOccurrenceForSlot(context, slot)
            }
        }
    }
}
