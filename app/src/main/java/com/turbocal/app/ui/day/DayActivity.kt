package com.turbocal.app.ui.day

import android.content.Intent
import android.os.Bundle
import android.widget.ListView
import com.turbocal.app.R
import com.turbocal.app.data.CalendarView
import com.turbocal.app.ui.base.CalendarActivity
import com.turbocal.app.ui.base.RowAdapter
import com.turbocal.app.ui.detail.DetailActivity
import com.turbocal.core.display.DayBuilder
import com.turbocal.core.display.Row
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate

/** One day: "+ Add event", then all-day events, then by time. 1/3 or LEFT/RIGHT change the day. */
class DayActivity : CalendarActivity() {
    private lateinit var list: ListView
    private lateinit var adapter: RowAdapter
    private var day: LocalDate = LocalDate.now()
    private var job: Job? = null

    override val currentDate get() = day

    override val view = CalendarView.DAY

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        setSoftkeys(getString(R.string.key_open), getString(R.string.key_options))
        list = findViewById(R.id.list)
        useRoundedSelector(list)
        adapter = RowAdapter(layoutInflater, ::calendarColor, dateColumn = false)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ ->
            when (val row = adapter.getItem(position)) {
                is Row.Event -> startActivity(Intent(this, DetailActivity::class.java).putExtra(DetailActivity.EXTRA_ID, row.eventId))
                // "+ Add event" (owner, round 12): the phone calendar's editor on this day.
                is Row.Add -> newEvent()
                is Row.Empty -> Unit
            }
        }
        observeStatus()
        show(dateFrom(intent, today))
        list.requestFocus()
    }

    private fun show(newDay: LocalDate) {
        day = newDay
        setTitleText(formats.dayHeader(day, today))
        job?.cancel()
        var first = true
        job = scope.launch {
            graph.repository.events(day, day.plusDays(1), zone).collect { events ->
                val rows = DayBuilder.build(events, day, zone, formats)
                if (first) {
                    first = false
                    adapter.submit(list, rows) { DayBuilder.initialIndex(rows) }
                    adapter.select(list, DayBuilder.initialIndex(rows))
                } else {
                    adapter.submit(list, rows) { DayBuilder.initialIndex(rows) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        show(dateFrom(intent, today))
    }

    override fun step(direction: Int) = show(day.plusDays(direction.toLong()))

    override fun goToday() = show(today)
}
