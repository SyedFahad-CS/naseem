package app.naseem.data

import android.content.Context
import app.naseem.ui.Hijri
import org.json.JSONArray
import java.time.LocalDate

/**
 * Islamic occasions from the bundled ShiaCal calendar (assets/shia_events.json: 228 events, 1448 to 1450 AH, 16 Jun 2026 to 6 May 2029).
 * Inside that range an occasion sits on the exact Gregorian date the calendar gives. Outside it, the same occasions
 * repeat on their Hijri month and day (taken from 1448), so those dates are approximate.
 */
data class Occasion(val date: LocalDate, val hy: Int, val hm: Int, val hd: Int, val kind: Char, val title: String, val about: String, val approx: Boolean = false)

object Occasions {
    const val CELEBRATION = 1
    const val COMMEMORATION = 2
    const val OTHER = 4
    fun kindBit(k: Char) = when (k) { 'B' -> CELEBRATION; 'M' -> COMMEMORATION; else -> OTHER }

    private var byDate: Map<LocalDate, List<Occasion>>? = null
    private var byHijri: Map<Int, List<Occasion>> = emptyMap()
    private var first: LocalDate = LocalDate.MAX
    private var last: LocalDate = LocalDate.MIN

    @Synchronized
    private fun load(ctx: Context) {
        if (byDate != null) return
        val arr = try { JSONArray(ctx.applicationContext.assets.open("shia_events.json").bufferedReader().use { it.readText() }) } catch (e: Exception) { JSONArray() }
        val list = ArrayList<Occasion>(arr.length())
        for (i in 0 until arr.length()) {
            val a = arr.getJSONArray(i)
            val d = a.getInt(0)
            list += Occasion(LocalDate.of(d / 10000, d / 100 % 100, d % 100), a.getInt(1), a.getInt(2), a.getInt(3), a.getString(4).firstOrNull() ?: 'O', a.getString(5), a.getString(6))
        }
        if (list.isNotEmpty()) { first = list.minOf { it.date }; last = list.maxOf { it.date } }
        // the earliest Hijri year in the file is the pattern that repeats outside the range
        val y0 = list.minOfOrNull { it.hy }
        byHijri = list.filter { it.hy == y0 }.groupBy { it.hm * 100 + it.hd }
        byDate = list.groupBy { it.date }
    }

    /** Occasions on a Gregorian date; [h] is that date's Hijri date, used only outside the calendar's range. */
    fun on(ctx: Context, date: LocalDate, h: Hijri.Day): List<Occasion> {
        load(ctx)
        if (!date.isBefore(first) && !date.isAfter(last)) return byDate?.get(date).orEmpty()
        return byHijri[h.month * 100 + h.day].orEmpty().map { it.copy(date = date, hy = h.year, hm = h.month, hd = h.day, approx = true) }
    }

    fun on(ctx: Context, date: LocalDate, offsetDays: Int): List<Occasion> = on(ctx, date, Hijri.of(date, offsetDays))

    fun inRange(ctx: Context, date: LocalDate): Boolean { load(ctx); return !date.isBefore(first) && !date.isAfter(last) }
}
