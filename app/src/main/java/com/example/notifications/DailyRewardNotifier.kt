package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object DailyRewardNotifier {
    const val CHANNEL_ID = "vice_drift_daily_rewards"
    const val NOTIFICATION_ID = 7001
    const val EXTRA_OPEN_DAILY_REWARDS = "extra_open_daily_rewards"
    private const val EXTRA_STREAK_DAY = "extra_streak_day"
    private const val EXTRA_REWARD_CREDITS = "extra_reward_credits"
    private const val REQUEST_CODE = 7701

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Daily Rewards & Streak Alerts",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when your Vice Drift daily login crate and streak bonus are ready."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun scheduleDailyReminder(
        context: Context,
        delayMs: Long,
        nextStreakDay: Long,
        nextRewardCredits: Long
    ) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildReceiverPendingIntent(context, nextStreakDay, nextRewardCredits)
        val triggerAt = System.currentTimeMillis() + delayMs.coerceAtLeast(60_000L)
        try {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
        } catch (e: Exception) {
            Log.w("DailyRewardNotifier", "Could not schedule daily reminder: ${e.message}")
        }
    }

    fun cancelDailyReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildReceiverPendingIntent(context, 1L, 250L)
        alarmManager.cancel(pendingIntent)
    }

    fun showRewardReminderNotification(
        context: Context,
        nextStreakDay: Long,
        nextRewardCredits: Long,
        isPreview: Boolean = false
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_DAILY_REWARDS, true)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (nextStreakDay > 1L) {
            "Keep Your Day $nextStreakDay Streak Alive!"
        } else {
            "Daily Street Crate Ready!"
        }
        val body = if (isPreview) {
            "Streak alerts active! Next crate: +$nextRewardCredits SC plus race payout multipliers."
        } else {
            "Claim +$nextRewardCredits SC today before midnight to grow your Vice Drift streak bonus."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (se: SecurityException) {
            Log.w("DailyRewardNotifier", "Notification permission missing: ${se.message}")
        }
    }

    private fun buildReceiverPendingIntent(
        context: Context,
        nextStreakDay: Long,
        nextRewardCredits: Long
    ): PendingIntent {
        val intent = Intent(context, DailyRewardReceiver::class.java).apply {
            putExtra(EXTRA_STREAK_DAY, nextStreakDay)
            putExtra(EXTRA_REWARD_CREDITS, nextRewardCredits)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun parseExtras(intent: Intent): Pair<Long, Long> {
        val day = intent.getLongExtra(EXTRA_STREAK_DAY, 1L)
        val credits = intent.getLongExtra(EXTRA_REWARD_CREDITS, 250L)
        return day to credits
    }
}

class DailyRewardReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val (streakDay, rewardCredits) = DailyRewardNotifier.parseExtras(intent)
        DailyRewardNotifier.showRewardReminderNotification(
            context = context,
            nextStreakDay = streakDay,
            nextRewardCredits = rewardCredits
        )
    }
}
