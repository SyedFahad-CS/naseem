package app.naseem.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.naseem.MainActivity
import app.naseem.R
import app.naseem.data.Occasions
import app.naseem.data.SettingsRepo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Reminders for the occasions in the Hijri calendar: on the morning (08:00) and/or the evening before (20:00). One alarm at a time, re-armed after it fires. */
object OccasionAlerts {
    const val CHANNEL = "occasions"
    private const val ACTION = "app.naseem.OCCASION_ALARM"
    private const val MORNING = 1
    private const val EVENING = 2

    fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "Islamic occasions", NotificationManager.IMPORTANCE_DEFAULT)
            ch.description = "Reminders for dates in the Hijri calendar"
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
    }

    private fun pending(ctx: Context, epochDay: Long, mode: Int): PendingIntent {
        val i = Intent(ctx, OccasionReceiver::class.java).setAction(ACTION).putExtra("day", epochDay).putExtra("mode", mode)
        return PendingIntent.getBroadcast(ctx, 7002, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private data class Slot(val at: ZonedDateTime, val day: LocalDate, val mode: Int)

    private fun next(ctx: Context, zone: ZoneId, offset: Int, modes: Int, kinds: Int, from: ZonedDateTime): Slot? {
        var best: Slot? = null
        val start = from.toLocalDate()
        for (add in 0L..400L) {
            val day = start.plusDays(add)
            if (Occasions.on(ctx, day, offset).none { kinds and Occasions.kindBit(it.kind) != 0 }) continue
            if (modes and MORNING != 0) {
                val t = day.atTime(LocalTime.of(8, 0)).atZone(zone)
                if (t.isAfter(from) && (best == null || t.isBefore(best.at))) best = Slot(t, day, MORNING)
            }
            if (modes and EVENING != 0) {
                val t = day.minusDays(1).atTime(LocalTime.of(20, 0)).atZone(zone)
                if (t.isAfter(from) && (best == null || t.isBefore(best.at))) best = Slot(t, day, EVENING)
            }
            // days are scanned in order; a later day cannot beat a slot already found two days ahead
            if (best != null && best.day.isBefore(day.minusDays(1))) break
        }
        return best
    }

    suspend fun reschedule(ctx: Context) {
        val s = SettingsRepo(ctx).current()
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val modes = s.occasionNotify and 3
        if (modes == 0 || s.occasionKinds and 7 == 0) { am.cancel(pending(ctx, 0, 0)); return }
        val zone = s.place?.zone ?: ZoneId.systemDefault()
        val slot = next(ctx, zone, s.hijriOffset, modes, s.occasionKinds, ZonedDateTime.now(zone)) ?: run { am.cancel(pending(ctx, 0, 0)); return }
        val whenMs = slot.at.toInstant().toEpochMilli()
        val pi = pending(ctx, slot.day.toEpochDay(), slot.mode)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi)
    }

    suspend fun notifyFor(ctx: Context, epochDay: Long, mode: Int) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val s = SettingsRepo(ctx).current()
        val day = LocalDate.ofEpochDay(epochDay)
        val list = Occasions.on(ctx, day, s.hijriOffset).filter { s.occasionKinds and Occasions.kindBit(it.kind) != 0 }
        if (list.isEmpty()) return
        createChannel(ctx)
        val first = list.first()
        val title = if (mode == EVENING) "Tomorrow: ${first.title}" else first.title
        val body = buildString {
            if (list.size > 1) append(list.drop(1).joinToString("\n") { "• ${it.title}" }).append("\n")
            append(if (first.approx) "Date is approximate." else first.about.take(240))
        }.trim()
        val open = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle(title)
            .setContentText(if (list.size > 1) "${list.size} occasions" else first.about.take(100))
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        NotificationManagerCompat.from(ctx).notify(3000 + mode, n)
    }
}

class OccasionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pr = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val day = intent.getLongExtra("day", Long.MIN_VALUE)
                // skip alarms that were delayed far past their time (phone off)
                if (day != Long.MIN_VALUE) {
                    val mode = intent.getIntExtra("mode", 1)
                    val due = LocalDate.ofEpochDay(day).atTime(if (mode == 2) 20 else 8, 0).minusDays(if (mode == 2) 1 else 0)
                    val late = java.time.Duration.between(due.atZone(ZoneId.systemDefault()), ZonedDateTime.now()).toHours()
                    if (late < 6) OccasionAlerts.notifyFor(app, day, mode)
                }
                OccasionAlerts.reschedule(app)
            } finally { pr.finish() }
        }
    }
}
