package com.mohamedg92.easynotes92b.birthdays

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.mohamedg92.easynotes92b.BirthdayStore
import com.mohamedg92.easynotes92b.MainActivity
import com.mohamedg92.easynotes92b.Person
import com.mohamedg92.easynotes92b.R
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

/**
 * For every person:
 *  - a notification at 10:00 the day before their birthday
 *  - an alarm at 22:00 the day before (2 hours before 00:00 of the birthday) that rings
 *    like a clock alarm and shows over the lock screen.
 * Only the next one of each is booked; it is re-booked when it fires, when the app opens,
 * after a reboot and after a time change.
 */
object BirthdayScheduler {
    const val CHANNEL_REMINDER = "birthday_reminder"
    const val CHANNEL_ALARM = "birthday_alarm"
    const val EXTRA_KIND = "kind"
    const val EXTRA_NAME = "name"
    const val EXTRA_CODE = "code"
    const val KIND_REMINDER = 1
    const val KIND_ALARM = 2
    const val ACTION_STOP = "com.mohamedg92.easynotes92b.STOP_ALARM"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDER, "Birthday reminders (10:00 the day before)", NotificationManager.IMPORTANCE_HIGH)
        )
        val alarm = NotificationChannel(CHANNEL_ALARM, "Birthday alarms (22:00 the night before)", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 800, 600, 800, 600, 800)
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(alarm)
    }

    fun code(personId: String, kind: Int) = abs("$personId-$kind".hashCode() % 1_000_000_000)

    private fun pending(context: Context, code: Int, kind: Int = 0, name: String = ""): PendingIntent {
        val intent = Intent(context, BirthdayReceiver::class.java)
            .setAction("bday.$code")
            .putExtra(EXTRA_KIND, kind)
            .putExtra(EXTRA_NAME, name)
            .putExtra(EXTRA_CODE, code)
        return PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    @Synchronized
    fun rescheduleAll(context: Context, people: List<Person>) {
        val am = context.getSystemService(AlarmManager::class.java)
        val prefs = context.getSharedPreferences("scheduler", Context.MODE_PRIVATE)
        prefs.getStringSet("codes", emptySet())!!.forEach { am.cancel(pending(context, it.toInt())) }

        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val booked = mutableSetOf<String>()
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()

        for (p in people) {
            val coming = p.occurrences(count = 2)

            coming.map { it.minusDays(1).atTime(10, 0).atZone(zone) }.firstOrNull { it.isAfter(now) }?.let { at ->
                val code = code(p.id, KIND_REMINDER)
                val pi = pending(context, code, KIND_REMINDER, p.name)
                val t = at.toInstant().toEpochMilli()
                try {
                    if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
                    else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
                    booked += code.toString()
                } catch (_: SecurityException) {
                }
            }

            coming.map { it.minusDays(1).atTime(22, 0).atZone(zone) }.firstOrNull { it.isAfter(now) }?.let { at ->
                val code = code(p.id, KIND_ALARM)
                val pi = pending(context, code, KIND_ALARM, p.name)
                val t = at.toInstant().toEpochMilli()
                try {
                    if (canExact) {
                        val show = PendingIntent.getActivity(
                            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                        )
                        am.setAlarmClock(AlarmManager.AlarmClockInfo(t, show), pi)
                    } else {
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
                    }
                    booked += code.toString()
                } catch (_: SecurityException) {
                }
            }
        }
        prefs.edit().putStringSet("codes", booked).apply()
    }
}

class BirthdayReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val code = intent.getIntExtra(BirthdayScheduler.EXTRA_CODE, 0)

        if (intent.action == BirthdayScheduler.ACTION_STOP) {
            nm.cancel(code)
            return
        }

        BirthdayScheduler.createChannels(context)
        val name = intent.getStringExtra(BirthdayScheduler.EXTRA_NAME).orEmpty()
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )

        try {
            when (intent.getIntExtra(BirthdayScheduler.EXTRA_KIND, 0)) {
                BirthdayScheduler.KIND_REMINDER -> {
                    val n = Notification.Builder(context, BirthdayScheduler.CHANNEL_REMINDER)
                        .setSmallIcon(R.drawable.ic_stat_note)
                        .setContentTitle("🎂 Tomorrow is $name's birthday")
                        .setContentText("Don't forget to wish $name a happy birthday!")
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build()
                    nm.notify(code, n)
                }
                BirthdayScheduler.KIND_ALARM -> {
                    val full = PendingIntent.getActivity(
                        context, code,
                        Intent(context, AlarmActivity::class.java)
                            .putExtra(BirthdayScheduler.EXTRA_NAME, name)
                            .putExtra(BirthdayScheduler.EXTRA_CODE, code)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    val stop = PendingIntent.getBroadcast(
                        context, code,
                        Intent(context, BirthdayReceiver::class.java)
                            .setAction(BirthdayScheduler.ACTION_STOP)
                            .putExtra(BirthdayScheduler.EXTRA_CODE, code),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    val n = Notification.Builder(context, BirthdayScheduler.CHANNEL_ALARM)
                        .setSmallIcon(R.drawable.ic_stat_note)
                        .setContentTitle("🎂 $name's birthday at midnight")
                        .setContentText("2 hours to go!")
                        .setCategory(Notification.CATEGORY_ALARM)
                        .setFullScreenIntent(full, true)
                        .setContentIntent(full)
                        .setOngoing(true)
                        .addAction(Notification.Action.Builder(null, "Got it", stop).build())
                        .build()
                    n.flags = n.flags or Notification.FLAG_INSISTENT  // keeps ringing until stopped
                    nm.notify(code, n)
                }
            }
        } catch (_: SecurityException) {
            // notifications not allowed
        }

        // Book the next one.
        BirthdayScheduler.rescheduleAll(context, BirthdayStore.load(context))
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        BirthdayScheduler.createChannels(context)
        BirthdayScheduler.rescheduleAll(context, BirthdayStore.load(context))
    }
}
