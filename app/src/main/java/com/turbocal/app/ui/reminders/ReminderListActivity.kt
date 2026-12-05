package com.turbocal.app.ui.reminders

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.widget.ListView
import com.turbocal.app.R
import com.turbocal.app.ui.base.CalendarActivity
import com.turbocal.app.ui.base.FlipBaseActivity
import com.turbocal.app.ui.base.RowAdapter
import com.turbocal.app.ui.day.DayActivity
import com.turbocal.app.ui.detail.DetailActivity
import com.turbocal.core.display.DisplayEvent
import com.turbocal.core.display.Formats
import com.turbocal.core.display.Row
import com.turbocal.core.notify.ReminderTexts
import com.turbocal.core.notify.Reminders
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * "Not done yet" (owner, round 10): what every reminder notification opens. It lists the
 * events that have notified and aren't completed (core Reminders.pending), until the end of
 * their day. OK on one asks Complete / Leave it; the left soft key completes it at once;
 * Options has Complete all, Open event and Open day. Completing is saved on the phone only.
 *
 * It cancels the notification it was opened from itself, because the Kyocera launcher
 * doesn't honour autoCancel.
 */
class ReminderListActivity : FlipBaseActivity() {
    private lateinit var list: ListView
    private lateinit var adapter: RowAdapter
    private var pending: List<DisplayEvent> = emptyList()
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val formats by lazy { Formats(Locale.getDefault(), DateFormat.is24HourFormat(this)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        setTitleText(getString(R.string.title_reminders))
        setSoftkeys(getString(R.string.key_choose), getString(R.string.key_options))
        list = findViewById(R.id.list)
        adapter = RowAdapter(layoutInflater, ::calendarColor, dateColumn = false)
        RowAdapter.styleList(list)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ -> eventAt(position)?.let { ask(it) } }
        dismissOpener(intent)

        val today = LocalDate.now(zone)
        // Re-read every minute too, so "past 25 min" stays true and finished days drop off.
        val minutes = flow {
            while (true) {
                emit(Unit)
                delay(60_000)
            }
        }
        scope.launch {
            graph.repository.events(today.minusDays(1), today.plusDays(1), zone).combine(minutes) { events, _ -> events }.collect { events ->
                pending = Reminders.pending(events, graph.prefs.reminderSettings(), zone, Instant.now())
                render()
            }
        }
        list.requestFocus()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dismissOpener(intent)
    }

    /** Opening a notification dismisses it here, explicitly (round 10 bug fix). */
    private fun dismissOpener(intent: Intent?) {
        val id = intent?.getIntExtra(EXTRA_NOTIFICATION_ID, 0) ?: 0
        if (id != 0) graph.reminders.notifier.cancel(id)
    }

    private fun render() {
        val now = Instant.now()
        val today = LocalDate.now(zone)
        val rows: List<Row> = if (pending.isEmpty()) {
            listOf(Row.Empty(today, getString(R.string.reminders_all_done)))
        } else {
            pending.map { e ->
                val day = e.time.firstDay(zone)
                Row.Event(
                    eventId = e.id,
                    date = day,
                    timeLabel = formats.rowTime(e.time, day, zone),
                    title = e.title.ifBlank { "(No title)" },
                    subtitle = ReminderTexts.since(e, zone, now),
                    color = e.color,
                )
            }
        }
        setStatusText(
            if (pending.isEmpty()) getString(R.string.reminders_none_status)
            else resources.getQuantityString(R.plurals.reminders_status, pending.size, pending.size),
        )
        adapter.submit(list, rows) { 0 }
    }

    private fun eventAt(position: Int): DisplayEvent? =
        (adapter.rows.getOrNull(position) as? Row.Event)?.let { row -> pending.firstOrNull { it.id == row.eventId } }

    private fun selected(): DisplayEvent? = eventAt(list.selectedItemPosition)

    /** OK on a row: complete it, or leave it for the next repeat (owner: "complete it or let it"). */
    private fun ask(e: DisplayEvent) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(e.title.ifBlank { "(No title)" })
            .setMessage(ReminderTexts.since(e, zone, Instant.now()))
            .setPositiveButton(R.string.reminder_complete) { _, _ -> complete(listOf(e)) }
            .setNegativeButton(R.string.reminder_leave, null)
            .show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.requestFocus()
    }

    private fun complete(events: List<DisplayEvent>) {
        if (events.isEmpty()) return
        scope.launch {
            val now = System.currentTimeMillis()
            for (e in events) graph.repository.complete(e, now)
            toast(if (events.size == 1) getString(R.string.reminder_completed) else getString(R.string.reminders_completed_n, events.size))
            // Moves the alarm and removes notifications with nothing left open.
            graph.reminders.rescheduleAsync()
        }
    }

    override fun onOptionsKey() {
        val e = selected()
        val actions = ArrayList<Pair<String, () -> Unit>>()
        // Round 12: Complete moved here from the left soft key, which now does nothing.
        if (e != null) actions += getString(R.string.reminder_complete) to { complete(listOf(e)) }
        if (pending.size > 1) actions += getString(R.string.reminders_complete_all) to { complete(pending) }
        if (e != null) {
            actions += getString(R.string.reminder_open_event) to {
                startActivity(Intent(this, DetailActivity::class.java).putExtra(DetailActivity.EXTRA_ID, e.id))
            }
        }
        actions += getString(R.string.reminder_open_day) to {
            val day = e?.time?.firstDay(zone) ?: LocalDate.now(zone)
            startActivity(CalendarActivity.intentFor(this, DayActivity::class.java, day).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        }
        AlertDialog.Builder(this).setItems(actions.map { it.first }.toTypedArray()) { _, which -> actions[which].second() }.show()
    }

    companion object {
        const val EXTRA_NOTIFICATION_ID = "notificationId"
    }
}
