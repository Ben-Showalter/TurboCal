package com.turbocal.core.notify

import com.turbocal.core.display.DisplayEvent
import com.turbocal.core.display.sortForDay
import com.turbocal.core.model.EventTime
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** The owner's notification settings (Settings > Notifications). */
data class ReminderSettings(
    val enabled: Boolean = true,
    /** Minutes before a timed event starts; 0 = at the start. All-day events ignore it. */
    val leadMinutes: Int = 5,
    /** When all-day events notify, on their first day. */
    val allDayTime: LocalTime = LocalTime.of(8, 0),
    /** Repeat while not completed, every this many minutes; 0 = off (owner, round 10: default 15). */
    val repeatMinutes: Int = 15,
)

/** Events that notify at the same instant: one notification for all of them. */
data class ReminderGroup(val at: Instant, val events: List<DisplayEvent>) {
    val allDay: Boolean get() = events.all { it.time is EventTime.AllDay }
}

/**
 * When each event notifies, and which notify together (AGENTS.md §8).
 * Pure, so the rules are unit-tested; the app only schedules one alarm for
 * the next group and posts it.
 */
object Reminders {
    val LEAD_CHOICES = listOf(0, 5, 10, 15, 30)
    val REPEAT_CHOICES = listOf(0, 5, 10, 15, 30, 60)

    fun notifyAt(e: DisplayEvent, s: ReminderSettings, zone: ZoneId): Instant = when (val t = e.time) {
        // All-day events: their first day at the chosen time; no lead.
        is EventTime.AllDay -> t.start.atTime(s.allDayTime).atZone(zone).toInstant()
        else -> t.startInstant(zone).minusSeconds(s.leadMinutes * 60L)
    }

    /**
     * The earliest notification strictly after [after], with every event that
     * notifies at that same instant ("wrap them together"), in Day-view order.
     * Null when notifications are off or nothing is due.
     */
    fun nextGroup(events: List<DisplayEvent>, s: ReminderSettings, zone: ZoneId, after: Instant): ReminderGroup? {
        if (!s.enabled) return null
        val due = events.filter { !it.completed }.map { it to notifyAt(it, s, zone) }.filter { it.second.isAfter(after) }
        val at = due.minOfOrNull { it.second } ?: return null
        val group = due.filter { it.second == at }.map { it.first }.distinctBy { it.id }
        return ReminderGroup(at, sortForDay(group, zone))
    }

    /** The group that notifies exactly at [at] (re-read at fire time, so edits since scheduling count). */
    fun groupAt(events: List<DisplayEvent>, s: ReminderSettings, zone: ZoneId, at: Instant): ReminderGroup? {
        if (!s.enabled) return null
        val group = events.filter { !it.completed && notifyAt(it, s, zone) == at }.distinctBy { it.id }
        return if (group.isEmpty()) null else ReminderGroup(at, sortForDay(group, zone))
    }

    /** Midnight after the last day the event touches: repeats stop then (owner, round 10). */
    fun repeatsUntil(e: DisplayEvent, zone: ZoneId): Instant = e.time.lastDay(zone).plusDays(1).atStartOfDay(zone).toInstant()

    /**
     * Events that have notified and aren't completed yet, until the end of their day: what the
     * reminder list shows and what the repeat notification is about. In Day-view order.
     */
    fun pending(events: List<DisplayEvent>, s: ReminderSettings, zone: ZoneId, now: Instant): List<DisplayEvent> {
        if (!s.enabled) return emptyList()
        val open = events.filter { e -> !e.completed && !notifyAt(e, s, zone).isAfter(now) && now.isBefore(repeatsUntil(e, zone)) }
        return sortForDay(open.distinctBy { it.id }, zone)
    }

    /**
     * When the next "not done" repeat is due: [ReminderSettings.repeatMinutes] after the last
     * repeat, or after the first reminder of the earliest open event if that is later. Null
     * when repeats are off, nothing is open, or every open event's day ends first.
     */
    fun nextRepeat(pending: List<DisplayEvent>, s: ReminderSettings, zone: ZoneId, lastRepeatAt: Instant?): Instant? {
        if (!s.enabled || s.repeatMinutes <= 0 || pending.isEmpty()) return null
        val firstNotified = pending.minOf { notifyAt(it, s, zone) }
        val anchor = if (lastRepeatAt != null && lastRepeatAt.isAfter(firstNotified)) lastRepeatAt else firstNotified
        val next = anchor.plusSeconds(s.repeatMinutes * 60L)
        return next.takeIf { t -> pending.any { t.isBefore(repeatsUntil(it, zone)) } }
    }
}
