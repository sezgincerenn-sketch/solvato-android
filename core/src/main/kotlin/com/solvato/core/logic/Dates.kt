// Tarih yardımcıları: gün anahtarı (YYYY-MM-DD), JS `toDateString` biçimi, takvim dönemleri. Hepsi yerel saatle; saat
// dilimi DayClock'tan gelir. iOS karşılığı Logic/Dates.swift (Foundation Date → java.time.Instant).
package com.solvato.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Swift `Date` karşılığı: zaman çizgisinde bir an */
typealias Date = Instant

enum class Period { week, month;
    val rawValue: String get() = name
}

data class DateRange(val from: Date, val to: Date)

class DayClock(val timeZone: ZoneId = ZoneId.systemDefault()) {
    private fun local(d: Date): ZonedDateTime = d.atZone(timeZone)

    /** Swift Calendar weekday: 1 = Pazar … 7 = Cumartesi */
    fun weekday(d: Date): Int = local(d).dayOfWeek.value % 7 + 1

    fun year(d: Date): Int = local(d).year
    fun month(d: Date): Int = local(d).monthValue
    fun day(d: Date): Int = local(d).dayOfMonth
    fun hour(d: Date): Int = local(d).hour
    fun minute(d: Date): Int = local(d).minute

    /** Web `todayKey(d)`: "2026-11-18" */
    fun dayKey(d: Date): String {
        val c = local(d)
        return "%04d-%02d-%02d".format(c.year, c.monthValue, c.dayOfMonth)
    }

    /** Web `new Date().toDateString()`: "Wed Nov 18 2026" (stats.lastPlayDate bu biçimde) */
    fun dateString(d: Date): String {
        val c = local(d)
        val days = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        return "${days[weekday(d) - 1]} ${months[c.monthValue - 1]} ${"%02d".format(c.dayOfMonth)} ${"%04d".format(c.year)}"
    }

    /** Yerel takvim günü → o günün başı (web `new Date(y, m, d)`; taşan gün/ay sonraki aya geçer) */
    fun date(year: Int, month: Int, day: Int): Date =
        LocalDate.of(year, 1, 1).plusMonths((month - 1).toLong()).plusDays((day - 1).toLong())
            .atStartOfDay(timeZone).toInstant()

    fun startOfDay(d: Date): Date {
        val c = local(d)
        return date(c.year, c.monthValue, c.dayOfMonth)
    }

    /** Web `periodRange`: "week" Pazartesi–Pazar, "month" 1'i–son günü; offset 1 = önceki dönem */
    fun periodRange(kind: Period, offset: Int = 0, now: Date): DateRange {
        val c = local(now)
        if (kind == Period.week) {
            val sinceMonday = (weekday(now) - 1 + 6) % 7 // Pzt=0 … Paz=6
            val from = date(c.year, c.monthValue, c.dayOfMonth - sinceMonday - 7 * offset)
            val f = local(from)
            return DateRange(from, date(f.year, f.monthValue, f.dayOfMonth + 6))
        }
        val from = date(c.year, c.monthValue - offset, 1)
        val f = local(from)
        return DateRange(from, date(f.year, f.monthValue + 1, 0))
    }

    /** from–to arasındaki her gün (ikisi de dahil) */
    fun eachDay(from: Date, to: Date): List<Date> {
        val out = mutableListOf<Date>()
        var d = startOfDay(from)
        while (d <= to) {
            out.add(d)
            val c = local(d)
            d = date(c.year, c.monthValue, c.dayOfMonth + 1)
        }
        return out
    }

    fun isFuture(d: Date, now: Date): Boolean = startOfDay(d) > startOfDay(now)
}

/** Web `Date.now()` karşılığı milisaniye */
fun epochMs(d: Date): Long = d.toEpochMilli()
fun dateFromMs(ms: Long): Date = Instant.ofEpochMilli(ms)
