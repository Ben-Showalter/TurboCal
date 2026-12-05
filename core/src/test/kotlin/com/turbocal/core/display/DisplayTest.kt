package com.turbocal.core.display

import com.turbocal.core.model.EventTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

class DisplayTest {
    private val zone = ZoneId.of("America/New_York")
    private val fmt = Formats(Locale.US, use24h = false)
    private val today = LocalDate.of(2026, 10, 27)

    private fun ev(id: Long, title: String, time: EventTime, color: Int = 1) =
        DisplayEvent(id, 1, "Cal", color, title, "", "", time)

    private fun at(s: String, e: String) = EventTime.Timed(Instant.parse(s), Instant.parse(e))

    private val events = listOf(
        ev(1, "Dentist", at("2026-10-28T13:30:00Z", "2026-10-28T14:30:00Z")),
        ev(2, "Holiday", EventTime.AllDay(LocalDate.of(2026, 10, 28), LocalDate.of(2026, 10, 30))),
        ev(3, "Late show", at("2026-10-29T02:00:00Z", "2026-10-29T06:00:00Z")), // 22:00 Oct 28 → 02:00 Oct 29
        ev(4, "", at("2026-10-26T12:00:00Z", "2026-10-26T13:00:00Z")),
    )

    private fun mark(r: Row) = r.dayMark?.let { "[${it.weekday} ${it.number}${if (it.isToday) "*" else ""}] " } ?: ""

    @Test fun `agenda groups by day with a date mark on each day's first row, keeps today, all-day first`() {
        val rows = AgendaBuilder.build(events, today.minusDays(60), today.plusDays(366), today, zone, fmt)
        val text = rows.map {
            mark(it) + when (it) {
                is Row.Event -> "${it.title} / ${it.detail}"
                is Row.Empty -> "- ${it.label}"
                is Row.Add -> "+"
            }
        }
        assertEquals(
            listOf(
                "[MON 26] (No title) / 8:00 AM",
                "[TUE 27*] - No events",
                "[WED 28] Holiday / All day", "Dentist / 9:30 AM", "Late show / 10:00 PM",
                "[THU 29] Holiday / All day", "Late show / until 2:00 AM",
            ),
            text,
        )
        assertEquals(1, AgendaBuilder.initialIndex(rows, today)) // today's "No events"
        assertEquals(2, AgendaBuilder.dayJump(rows, 1, +1))
        assertEquals(5, AgendaBuilder.dayJump(rows, 3, +1)) // from the middle of a day to the next day's first row
        assertEquals(2, AgendaBuilder.dayJump(rows, 5, -1))
        assertEquals(2, AgendaBuilder.dayJump(rows, 6, -1)) // previous day's first row, not its last
        assertEquals(null, AgendaBuilder.dayJump(rows, 0, -1))
        assertEquals(null, AgendaBuilder.dayJump(rows, 6, +1))
        assertEquals(rows.size - 1, AgendaBuilder.initialIndex(rows, LocalDate.of(2027, 1, 1)))
        assertEquals(rows.size, rows.map { it.stableId }.toSet().size)
    }

    @Test fun `detail line joins time and place`() {
        val withPlace = DayBuilder.build(listOf(events[0].copy(location = "Main St Dental")), LocalDate.of(2026, 10, 28), zone, fmt)
        val dentist = withPlace.filterIsInstance<Row.Event>().single()
        assertEquals("9:30 AM · Main St Dental", dentist.detail)
        assertEquals(null, dentist.dayMark) // the Day view's title names the day
    }

    @Test fun `completed events get a check mark and stay in place`() {
        val day = LocalDate.of(2026, 10, 28)
        val rows = DayBuilder.build(events.map { if (it.id == 1L) it.copy(completed = true) else it }, day, zone, fmt)
        val dentist = rows.filterIsInstance<Row.Event>().single { it.eventId == 1L }
        assertEquals("\u2713 Dentist", dentist.title)
        assertTrue(dentist.completed)
        assertEquals(false, rows.filterIsInstance<Row.Event>().single { it.eventId == 2L }.completed)
    }

    @Test fun `day view starts with Add, lists all-day first, empty day gets a row`() {
        val rows = DayBuilder.build(events, LocalDate.of(2026, 10, 28), zone, fmt)
        assertEquals(Row.Add(LocalDate.of(2026, 10, 28), "+ Add event"), rows.first())
        assertEquals(listOf("Holiday", "Dentist", "Late show"), rows.drop(1).map { (it as Row.Event).title })
        assertEquals(1, DayBuilder.initialIndex(rows)) // focus on the first event, one Up reaches Add
        val empty = DayBuilder.build(events, LocalDate.of(2026, 11, 3), zone, fmt)
        assertTrue(empty[0] is Row.Add)
        assertTrue(empty[1] is Row.Empty)
        assertEquals(0, DayBuilder.initialIndex(empty)) // an empty day starts on Add
        assertEquals(rows.size, rows.map { it.stableId }.toSet().size)
    }

    @Test fun `month grid is six weeks from the first weekday and lists every event per cell`() {
        val g = MonthGrid.build(YearMonth.of(2026, 10), DayOfWeek.SUNDAY, today, events, zone)
        assertEquals(42, g.cells.size)
        assertEquals(LocalDate.of(2026, 9, 27), g.gridStart)
        assertEquals(DayOfWeek.SUNDAY, g.gridStart.dayOfWeek)
        // Day-view order: all-day first, then by time; the multi-day holiday is in both cells.
        val oct28 = g.cells.first { it.date == LocalDate.of(2026, 10, 28) }
        assertEquals(listOf("Holiday", "Dentist", "Late show"), oct28.events.map { it.title })
        val oct29 = g.cells.first { it.date == LocalDate.of(2026, 10, 29) }
        assertEquals(listOf("Holiday", "Late show"), oct29.events.map { it.title })
        assertTrue(g.cells.first { it.date == today }.isToday)
        assertTrue(g.cells.first { it.date == LocalDate.of(2026, 10, 30) }.events.isEmpty()) // DTEND exclusive
        val monday = MonthGrid.range(YearMonth.of(2026, 11), DayOfWeek.MONDAY).first
        assertEquals(LocalDate.of(2026, 10, 26), monday)
    }

    @Test fun `week shows all seven days with a date mark each, empty days included`() {
        val start = WeekBuilder.weekStart(today, DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 10, 25), start)
        assertEquals(LocalDate.of(2026, 10, 26), WeekBuilder.weekStart(today, DayOfWeek.MONDAY))
        val rows = WeekBuilder.build(events, start, today, zone, fmt)
        val marked = rows.filter { it.dayMark != null }.map { it.date }
        assertEquals((25..31).map { LocalDate.of(2026, 10, it) }, marked)
        assertEquals(listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT"), rows.mapNotNull { it.dayMark?.weekday })
        assertEquals(listOf(today), rows.filter { it.dayMark?.isToday == true }.map { it.date })
        // Sunday 25th has nothing; the holiday shows on the 28th and 29th.
        assertTrue(rows[0] is Row.Empty)
        assertEquals(2, rows.filterIsInstance<Row.Event>().count { it.title == "Holiday" })
        assertEquals("This week", fmt.weekTitle(start, today, start))
        assertEquals("Next week", fmt.weekTitle(start.plusWeeks(1), today, start))
        assertEquals("Last week", fmt.weekTitle(start.minusWeeks(1), today, start))
        assertEquals("Nov 8 – 14", fmt.weekTitle(start.plusWeeks(2), today, start))
        assertEquals("Oct 29 – Nov 4", fmt.weekTitle(LocalDate.of(2026, 10, 29), today, start))
        assertEquals("Dec 27 – Jan 2, 2027", fmt.weekTitle(LocalDate.of(2026, 12, 27), today, start))
    }

    @Test fun `month navigation`() {
        assertEquals(LocalDate.of(2026, 11, 3), MonthNav.move(today, 0, 1))
        assertEquals(LocalDate.of(2026, 10, 26), MonthNav.move(today, -1, 0))
        assertEquals(LocalDate.of(2026, 2, 28), MonthNav.shiftMonth(LocalDate.of(2026, 1, 31), 1))
    }

    @Test fun `detail and status text`() {
        assertEquals("Wed, Oct 28\n9:30 AM – 10:30 AM", fmt.detailWhen(events[0].time, zone, today))
        assertEquals("Wed, Oct 28 – Thu, Oct 29\nAll day", fmt.detailWhen(events[1].time, zone, today))
        assertEquals("Wed, Oct 28 10:00 PM –\nThu, Oct 29 2:00 AM", fmt.detailWhen(events[2].time, zone, today))
        val now = Instant.parse("2026-10-27T15:00:00Z").toEpochMilli()
        val earlier = Instant.parse("2026-10-27T14:42:00Z").toEpochMilli()
        assertEquals("Synced 10:42 AM", fmt.feedStatus(true, earlier, null, now, zone))
        assertEquals("Error: No connection · last good 10:42 AM", fmt.feedStatus(true, earlier, "No connection", now, zone))
        assertEquals("Error: No connection · no data yet", fmt.feedStatus(true, null, "No connection", now, zone))
        assertEquals("Off · Never synced", fmt.feedStatus(false, null, null, now, zone))
        assertEquals("Synced yesterday 10:42 AM", fmt.synced(earlier - 86_400_000, now, zone))
        assertEquals("Synced 10:42 AM", fmt.syncedShort(earlier, now, zone))
        assertEquals("Synced Oct 26", fmt.syncedShort(earlier - 86_400_000, now, zone))
        assertEquals("Never synced", fmt.syncedShort(null, now, zone))
        assertEquals("Fri, Jan 1, 2027", fmt.dayHeader(LocalDate.of(2027, 1, 1), today))
    }

    @Test fun `24 hour format`() {
        assertEquals("09:30", Formats(Locale.UK, use24h = true).rowTime(events[0].time, LocalDate.of(2026, 10, 28), zone))
    }
}
