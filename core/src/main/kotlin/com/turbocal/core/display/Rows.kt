package com.turbocal.core.display

import com.turbocal.core.model.EventTime
import java.time.LocalDate
import java.time.ZoneId

/**
 * One line in the Agenda, Week or Day list (round 11: no header rows). The first row of each
 * day carries a [DayMark], drawn as the date column on the left; every row is focusable.
 */
sealed class Row {
    abstract val stableId: Long
    abstract val date: LocalDate

    /** The date column on a day's first row: "FRI" over "4"; today is drawn in a teal circle. */
    abstract val dayMark: DayMark?

    data class Event(
        val eventId: Long,
        override val date: LocalDate,
        val timeLabel: String,
        val title: String,
        /** Location, or for reminders how long ago it started; may be empty. */
        val subtitle: String,
        val color: Int,
        /** Completed from its reminder: drawn with a ✓ (already in [title]) and secondary text. */
        val completed: Boolean = false,
        override val dayMark: DayMark? = null,
    ) : Row() {
        // An event shown on several days needs a distinct id per day.
        override val stableId get() = eventId * 4096 + Math.floorMod(date.toEpochDay(), 4096L)

        /** The small line under the title: "9:30 AM · Main St Dental". */
        val detail: String get() = if (subtitle.isEmpty()) timeLabel else "$timeLabel · $subtitle"
    }

    data class Empty(override val date: LocalDate, val label: String, override val dayMark: DayMark? = null) : Row() {
        override val stableId get() = -(date.toEpochDay() * 2 + 2)
    }

    /** The Day view's first row (owner, round 12): OK adds an event on [date]. */
    data class Add(override val date: LocalDate, val label: String) : Row() {
        override val stableId get() = -(date.toEpochDay() * 2 + 1)
        override val dayMark: DayMark? get() = null
    }
}

data class DayMark(val weekday: String, val number: String, val isToday: Boolean)

private val NO_TITLE = "(No title)"

/** All-day first, then by start, then title — the order every view uses. */
internal fun sortForDay(events: List<DisplayEvent>, zone: ZoneId) = events.sortedWith(
    compareBy<DisplayEvent>({ if (it.time is EventTime.AllDay) 0 else 1 }, { it.time.startInstant(zone) }, { it.title.lowercase() }),
)

private fun eventRow(e: DisplayEvent, day: LocalDate, zone: ZoneId, fmt: Formats, mark: DayMark? = null) = Row.Event(
    eventId = e.id,
    date = day,
    timeLabel = fmt.rowTime(e.time, day, zone),
    title = Formats.doneTitle(e.title.ifBlank { NO_TITLE }, e.completed),
    subtitle = e.location,
    color = e.color,
    completed = e.completed,
    dayMark = mark,
)

/**
 * Agenda: every day that has events, plus today always (with a "No events"
 * row when empty), so the list can open on today. A day's first row carries
 * its date mark. An event shows on every day it covers.
 */
object AgendaBuilder {
    fun build(
        events: List<DisplayEvent>,
        from: LocalDate,
        toExclusive: LocalDate,
        today: LocalDate,
        zone: ZoneId,
        fmt: Formats,
        includeEmptyDays: Boolean = false,
    ): List<Row> {
        val byDay = java.util.TreeMap<LocalDate, MutableList<DisplayEvent>>()
        if (includeEmptyDays) {
            var d = from
            while (d.isBefore(toExclusive)) {
                byDay[d] = mutableListOf()
                d = d.plusDays(1)
            }
        }
        for (e in events) {
            var d = maxOf(e.time.firstDay(zone), from)
            val last = minOf(e.time.lastDay(zone), toExclusive.minusDays(1))
            while (!d.isAfter(last)) {
                if (e.time.occursOn(d, zone)) byDay.getOrPut(d) { mutableListOf() }.add(e)
                d = d.plusDays(1)
            }
        }
        if (!today.isBefore(from) && today.isBefore(toExclusive)) byDay.getOrPut(today) { mutableListOf() }

        val rows = ArrayList<Row>()
        for ((day, list) in byDay) {
            val mark = fmt.dayMark(day, today)
            if (list.isEmpty()) rows += Row.Empty(day, "No events", mark)
            sortForDay(list, zone).forEachIndexed { i, e -> rows += eventRow(e, day, zone, fmt, if (i == 0) mark else null) }
        }
        return rows
    }

    /** Index of the row to focus first: the first row on [day] or after it (today's first event, or its "No events" row). */
    fun initialIndex(rows: List<Row>, day: LocalDate): Int {
        val i = rows.indexOfFirst { !it.date.isBefore(day) }
        return if (i < 0) (rows.size - 1).coerceAtLeast(0) else i
    }

    /** First row of the next/previous day that has rows; null at the ends. */
    fun dayJump(rows: List<Row>, fromIndex: Int, direction: Int): Int? {
        val current = rows.getOrNull(fromIndex)?.date ?: return null
        if (direction > 0) return rows.indexOfFirst { it.date.isAfter(current) }.takeIf { it >= 0 }
        val previous = rows.lastOrNull { it.date.isBefore(current) }?.date ?: return null
        return rows.indexOfFirst { it.date == previous }
    }

    fun dayOf(row: Row): LocalDate = row.date
}

/** Week view: all seven days, each with its date mark, empty days included. */
object WeekBuilder {
    fun weekStart(day: LocalDate, firstDayOfWeek: java.time.DayOfWeek): LocalDate =
        day.minusDays(Math.floorMod(day.dayOfWeek.value - firstDayOfWeek.value, 7).toLong())

    fun build(events: List<DisplayEvent>, weekStart: LocalDate, today: LocalDate, zone: ZoneId, fmt: Formats): List<Row> =
        AgendaBuilder.build(events, weekStart, weekStart.plusDays(7), today, zone, fmt, includeEmptyDays = true)
}

/**
 * Day view: "+ Add event" first (owner, round 12), then that day's events, all-day ones at the
 * top; no date marks (the title names the day).
 */
object DayBuilder {
    const val ADD_EVENT = "+ Add event"

    fun build(events: List<DisplayEvent>, day: LocalDate, zone: ZoneId, fmt: Formats): List<Row> {
        val list = sortForDay(events.filter { it.time.occursOn(day, zone) }, zone)
        val add = Row.Add(day, ADD_EVENT)
        if (list.isEmpty()) return listOf(add, Row.Empty(day, "No events"))
        return listOf(add) + list.map { eventRow(it, day, zone, fmt) }
    }

    /** Focus starts on the first event; on an empty day, on "+ Add event". */
    fun initialIndex(rows: List<Row>): Int = rows.indexOfFirst { it is Row.Event }.takeIf { it >= 0 } ?: 0
}
