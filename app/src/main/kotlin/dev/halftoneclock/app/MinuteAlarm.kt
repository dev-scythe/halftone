package dev.halftoneclock.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Schedules one alarm for the start of the next minute.
 *
 * It uses the non-waking clock type (RTC, not RTC_WAKEUP), so a sleeping phone is never woken just
 * to redraw a widget nobody can see. When the phone wakes, a pending alarm fires straight away and
 * the widget catches up. There is no background service and no wake lock.
 */
object MinuteAlarm {

    const val ACTION_TICK = "dev.halftoneclock.app.TICK"

    fun schedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = nextMinuteMillis()
        val intent = pendingIntent(context)
        val canBeExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarms.canScheduleExactAlarms()
        } else {
            true
        }
        if (canBeExact) {
            alarms.setExact(AlarmManager.RTC, triggerAt, intent)
        } else {
            // Without the exact-alarm permission the update may arrive a little late. Still correct.
            alarms.set(AlarmManager.RTC, triggerAt, intent)
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ClockWidgetProvider::class.java).setAction(ACTION_TICK)
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** A few milliseconds past the boundary, so the redraw never reads the previous minute. */
    private fun nextMinuteMillis(): Long {
        val now = System.currentTimeMillis()
        return (now / 60_000L + 1L) * 60_000L + 200L
    }
}
