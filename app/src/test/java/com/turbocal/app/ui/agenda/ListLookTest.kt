package com.turbocal.app.ui.agenda

import android.os.Looper
import android.view.KeyEvent
import android.widget.ListView
import com.turbocal.app.R
import com.turbocal.app.ui.week.WeekActivity
import com.turbocal.core.display.Row
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Round 11 (date column): every row is selectable, focus stays on the list, and the selected
 * row is marked selected so its event part draws the focus box (the list's selector is clear).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h427dp-port-ldpi")
class ListLookTest {
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test fun `agenda opens on today's row, which is selected and has the date column`() {
        val activity = Robolectric.buildActivity(AgendaActivity::class.java).setup().visible().get()
        idle()
        val list = activity.findViewById<ListView>(R.id.list)
        assertEquals(R.id.list, activity.currentFocus?.id)
        val row = list.adapter.getItem(list.selectedItemPosition) as Row
        assertTrue(row.dayMark!!.isToday)
        val child = list.getChildAt(list.selectedItemPosition - list.firstVisiblePosition)
        assertNotNull(child)
        assertTrue(child.isSelected)
        assertTrue(child.findViewById<android.view.View>(R.id.event_part).isSelected)
        assertTrue(android.R.attr.state_selected in child.findViewById<android.view.View>(R.id.event_part).drawableState)
    }

    @Test fun `day starts on its first event with + Add event one row up`() {
        val activity = Robolectric.buildActivity(com.turbocal.app.ui.day.DayActivity::class.java).setup().visible().get()
        idle()
        val list = activity.findViewById<ListView>(R.id.list)
        assertTrue(list.adapter.getItem(0) is Row.Add)
        // An empty database: the day is empty, so focus starts on Add.
        assertEquals(0, list.selectedItemPosition)
        assertEquals(R.id.list, activity.currentFocus?.id)
    }

    @Test fun `week has seven selectable days and the D-pad walks them without losing focus`() {
        val activity = Robolectric.buildActivity(WeekActivity::class.java).setup().visible().get()
        idle()
        val list = activity.findViewById<ListView>(R.id.list)
        assertEquals(7, list.adapter.count) // an empty database: one "No events" row per day
        assertEquals(7, (0 until 7).count { (list.adapter.getItem(it) as Row).dayMark != null })
        repeat(10) {
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN))
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_DOWN))
            idle()
            assertEquals(R.id.list, activity.currentFocus?.id)
        }
        assertEquals(6, list.selectedItemPosition) // no wrap at the end
    }
}
