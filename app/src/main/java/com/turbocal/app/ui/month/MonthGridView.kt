package com.turbocal.app.ui.month

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.KeyEvent
import android.view.View
import com.turbocal.app.R
import com.turbocal.core.display.Formats
import com.turbocal.core.display.MonthGrid
import com.turbocal.core.feeds.FeedColors
import java.time.LocalDate

/**
 * The six-week grid (round 11, the owner's "dots, teal day" look): no cell borders; each day
 * is its number (16sp) centred over up to 3 dots in its events' calendar colours. The selected
 * day is a filled teal rounded block with the number and dots in tcOnAccent; today, when not
 * selected, is a bold teal number with an underline; days outside the month are dimmed. It
 * owns the D-pad while focused. Colours come from the theme, so it follows Dark/Light.
 */
class MonthGridView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    interface Listener {
        fun onMove(dx: Int, dy: Int)
        fun onOpen()
    }

    var listener: Listener? = null

    private var grid: MonthGrid? = null
    private var selected: LocalDate? = null
    private var letters: List<String> = emptyList()
    private var centerDown = false

    private fun attr(id: Int): Int {
        val a = context.obtainStyledAttributes(intArrayOf(id))
        try {
            return a.getColor(0, 0)
        } finally {
            a.recycle()
        }
    }

    private val accent = attr(R.attr.tcAccent)
    private val onAccent = attr(R.attr.tcOnAccent)
    private val primary = attr(R.attr.tcTextPrimary)
    private val secondary = attr(R.attr.tcTextSecondary)
    private val accentText = attr(R.attr.tcAccentText)
    private val light = context.obtainStyledAttributes(intArrayOf(R.attr.tcIsLight)).let { a ->
        try {
            a.getBoolean(0, false)
        } finally {
            a.recycle()
        }
    }

    private fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)
    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    private val number = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = sp(16f) }
    private val header = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = sp(11f); color = secondary }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val corner = dp(5f)

    init {
        isFocusable = true
        isFocusableInTouchMode = false
    }

    fun show(grid: MonthGrid, selected: LocalDate, formats: Formats) {
        this.grid = grid
        this.selected = selected
        letters = grid.cells.take(7).map { formats.weekdayLetter(it.date) }
        invalidate()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> listener?.onMove(-1, 0)
            KeyEvent.KEYCODE_DPAD_RIGHT -> listener?.onMove(1, 0)
            KeyEvent.KEYCODE_DPAD_UP -> listener?.onMove(0, -1)
            KeyEvent.KEYCODE_DPAD_DOWN -> listener?.onMove(0, 1)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> centerDown = event.repeatCount == 0 || centerDown
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            // Act on UP only for a press this view saw go down (guide §1).
            if (centerDown && !event.isCanceled) listener?.onOpen()
            centerDown = false
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: android.graphics.Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        if (!gainFocus) centerDown = false
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val g = grid ?: return
        // Every edge is snapped to a whole pixel: at the E4810's ~0.75 density a
        // 1dp shape on a fractional position can vanish (owner, round 6).
        val headerH = Math.round(dp(16f))
        val colX = IntArray(8) { Math.round(width * it / 7f) }
        val rowY = IntArray(MonthGrid.WEEKS + 1) { headerH + Math.round((height - headerH) * it / MonthGrid.WEEKS.toFloat()) }

        // Weekday letters, no band (round 11).
        for (c in 0 until 7) {
            canvas.drawText(letters.getOrElse(c) { "" }, (colX[c] + colX[c + 1]) / 2f, headerH - dp(4f), header)
        }

        val dot = maxOf(3, Math.round(resources.getDimension(R.dimen.month_dot)))
        val dotGap = maxOf(2, Math.round(dp(2f)))
        val underline = maxOf(1, Math.round(dp(1f)))
        val fm = number.fontMetrics
        val numberH = fm.descent - fm.ascent
        val gapBelowNumber = Math.round(dp(2f))
        val blockH = numberH + gapBelowNumber + dot

        g.cells.forEachIndexed { i, cell ->
            val left = colX[i % 7].toFloat()
            val right = colX[i % 7 + 1].toFloat()
            val top = rowY[i / 7].toFloat()
            val bottom = rowY[i / 7 + 1].toFloat()
            val isSelected = cell.date == selected
            // Out-of-month days are dimmed, not filled (round 11).
            val alpha = if (cell.inMonth) 255 else 90

            // Selected day: a filled teal rounded block; number and dots on it in tcOnAccent.
            if (isSelected) {
                fill.color = accent
                fill.alpha = 255
                val inset = Math.round(dp(1.5f)).toFloat()
                canvas.drawRoundRect(left + inset, top + inset, right - inset, bottom - inset, corner, corner, fill)
            }

            // The number and its dots, centred together in the cell.
            val blockTop = Math.round(top + (bottom - top - blockH) / 2f).toFloat()
            val baseline = Math.round(blockTop - fm.ascent).toFloat()
            val cx = (left + right) / 2f
            val label = cell.date.dayOfMonth.toString()
            number.isFakeBoldText = isSelected || cell.isToday // stock font has no bold (guide §4)
            number.color = when {
                isSelected -> onAccent
                cell.isToday -> accentText
                else -> primary
            }
            number.alpha = alpha
            canvas.drawText(label, cx, baseline, number)
            if (cell.isToday && !isSelected) {
                // Today, when not selected: bold teal number with a short underline.
                val w = number.measureText(label)
                fill.color = accentText
                fill.alpha = 255
                val uy = Math.round(baseline + fm.descent / 2f).toFloat()
                canvas.drawRect(Math.round(cx - w / 2f).toFloat(), uy, Math.round(cx + w / 2f).toFloat(), uy + underline, fill)
            }

            // Up to 3 dots in the events' calendar colours (Day-view order); the list below gives the count.
            val shown = minOf(cell.events.size, MAX_DOTS)
            if (shown > 0) {
                val total = shown * dot + (shown - 1) * dotGap
                var x = Math.round(cx - total / 2f)
                val y = Math.round(blockTop + numberH + gapBelowNumber)
                for (k in 0 until shown) {
                    fill.color = if (isSelected) onAccent else FeedColors.forTheme(cell.events[k].color, light)
                    fill.alpha = alpha
                    canvas.drawOval(x.toFloat(), y.toFloat(), (x + dot).toFloat(), (y + dot).toFloat(), fill)
                    x += dot + dotGap
                }
            }
        }
        fill.alpha = 255
    }

    companion object {
        private const val MAX_DOTS = 3
    }
}
