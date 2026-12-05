package com.turbocal.app.ui.base

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ListView
import android.widget.TextView
import com.turbocal.app.R
import com.turbocal.core.display.Row

/**
 * Agenda/Week/Day rows for a ListView (round 11, the owner's "date column" look): every row is
 * selectable; a day's first row shows its date on the left. Stable ids let [submit] keep the
 * selection on the same row when data changes.
 */
class RowAdapter(
    private val inflater: LayoutInflater,
    /** Maps a calendar colour to the theme's version (FlipBaseActivity.calendarColor). */
    private val colorFor: (Int) -> Int = { it },
    /** Agenda and Week show the date column; Day and "Not done yet" leave it out. */
    private val dateColumn: Boolean = true,
) : BaseAdapter() {
    var rows: List<Row> = emptyList()
        private set

    /** Replace the rows, keeping the selected row (by id) selected, else the nearest one. */
    fun submit(list: ListView, newRows: List<Row>, fallbackIndex: () -> Int) {
        val selectedId = list.selectedItemId.takeIf { list.selectedItemPosition != ListView.INVALID_POSITION }
        rows = newRows
        notifyDataSetChanged()
        val keep = selectedId?.let { id -> newRows.indexOfFirst { it.stableId == id }.takeIf { it >= 0 } }
        select(list, keep ?: fallbackIndex())
    }

    /** Selects [index] and scrolls it into view. */
    fun select(list: ListView, index: Int) {
        if (rows.isEmpty()) return
        list.setSelectionFromTop(index.coerceIn(0, rows.size - 1), list.height / 4)
    }

    companion object {
        /**
         * Lists of these rows (round 11): the rounded focus box (owner, round 4) is drawn by each
         * row's event part (row_event.xml), not across the date column, so the list's own
         * selector is clear; days are separated by the rows' own rule, so no list divider.
         */
        fun styleList(list: ListView) {
            list.selector = ColorDrawable(Color.TRANSPARENT)
            list.divider = null
            list.dividerHeight = 0
        }
    }

    override fun getCount() = rows.size
    override fun getItem(position: Int): Row = rows[position]
    override fun getItemId(position: Int) = rows[position].stableId
    override fun hasStableIds() = true

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val v = convertView ?: inflater.inflate(R.layout.row_event, parent, false)
        val row = rows[position]
        val mark = row.dayMark
        v.findViewById<View>(R.id.day_rule).visibility = if (dateColumn && mark != null && position > 0) View.VISIBLE else View.GONE
        v.findViewById<View>(R.id.day_col).visibility = if (dateColumn) View.VISIBLE else View.GONE
        val weekday = v.findViewById<TextView>(R.id.weekday)
        val number = v.findViewById<TextView>(R.id.day_number)
        weekday.text = mark?.weekday ?: ""
        number.text = mark?.number ?: ""
        val theme = number.context as? FlipBaseActivity
        if (mark?.isToday == true) {
            number.setBackgroundResource(R.drawable.date_today)
            theme?.let { number.setTextColor(it.themeColor(R.attr.tcOnAccent)) }
            theme?.let { weekday.setTextColor(it.themeColor(R.attr.tcAccentText)) }
        } else {
            number.background = null
            theme?.let { number.setTextColor(it.themeColor(R.attr.tcTextPrimary)) }
            theme?.let { weekday.setTextColor(it.themeColor(R.attr.tcTextSecondary)) }
        }

        val bar = v.findViewById<View>(R.id.color_bar)
        val title = v.findViewById<TextView>(R.id.title)
        val detail = v.findViewById<TextView>(R.id.detail)
        // The title's own colour, kept so a recycled view can go back to it.
        if (title.tag == null) title.tag = title.textColors
        when (row) {
            is Row.Add -> {
                // "+ Add event" (Day view, round 12): accent text, no colour bar.
                bar.setBackgroundColor(Color.TRANSPARENT)
                title.text = row.label
                theme?.let { title.setTextColor(it.themeColor(R.attr.tcAccentText)) }
                detail.visibility = View.GONE
            }
            is Row.Empty -> {
                bar.setBackgroundColor(Color.TRANSPARENT)
                title.text = row.label
                title.setTextColor(detail.textColors)
                detail.visibility = View.GONE
            }
            is Row.Event -> {
                bar.setBackgroundColor(colorFor(row.color))
                title.text = row.title
                // Completed (round 10): the ✓ is in the title; draw it in the secondary colour.
                title.setTextColor(if (row.completed) detail.textColors else title.tag as ColorStateList)
                detail.text = row.detail
                detail.visibility = if (row.detail.isEmpty()) View.GONE else View.VISIBLE
            }
        }
        return v
    }
}
