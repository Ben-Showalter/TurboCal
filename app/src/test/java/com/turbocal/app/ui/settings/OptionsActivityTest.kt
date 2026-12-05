package com.turbocal.app.ui.settings

import android.app.AlertDialog
import android.os.Looper
import android.view.KeyEvent
import android.widget.ListView
import com.turbocal.app.R
import com.turbocal.app.data.CalendarView
import com.turbocal.app.data.Prefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

/**
 * The Options list (rounds 12 and 13): headers are skipped, settings open a drop-down, the
 * View drop-down ends with "Set default view…", categories open their own page, Back leaves.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OptionsActivityTest {
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun key(activity: OptionsActivity, code: Int) {
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        idle()
    }

    private fun latestDialog(): AlertDialog = (ShadowAlertDialog.getLatestAlertDialog() as AlertDialog?)!!

    @Test fun `focus starts on View, never lands on a header, and walks the whole list`() {
        val activity = Robolectric.buildActivity(OptionsActivity::class.java).setup().visible().get()
        idle()
        val list = activity.findViewById<ListView>(R.id.list)
        assertEquals(R.id.list, activity.currentFocus?.id)
        assertEquals(0, list.selectedItemPosition) // View is the first row
        repeat(list.adapter.count + 2) {
            key(activity, KeyEvent.KEYCODE_DPAD_DOWN)
            assertTrue(list.adapter.isEnabled(list.selectedItemPosition))
            assertEquals(R.id.list, activity.currentFocus?.id)
        }
        assertEquals(list.adapter.count - 1, list.selectedItemPosition) // no wrap at the end
    }

    @Test fun `View lists the four views, then Set default view opens its own drop-down`() {
        val activity = Robolectric.buildActivity(OptionsActivity::class.java).setup().visible().get()
        idle()
        key(activity, KeyEvent.KEYCODE_DPAD_CENTER)
        val views = latestDialog()
        assertTrue(views.isShowing)
        assertEquals(5, views.listView.adapter.count) // Month, Week, Day, Agenda, Set default view…
        assertEquals(activity.getString(R.string.options_set_default), views.listView.adapter.getItem(4))
        shadowOf(views.listView).performItemClick(4)
        idle()
        val defaults = latestDialog()
        assertTrue(defaults !== views)
        assertEquals(4, defaults.listView.adapter.count)
        shadowOf(defaults.listView).performItemClick(CalendarView.WEEK.ordinal)
        idle()
        assertEquals(CalendarView.WEEK, Prefs(activity).startView)
    }

    @Test fun `a settings category opens its own page`() {
        val activity = Robolectric.buildActivity(OptionsActivity::class.java).setup().visible().get()
        idle()
        val list = activity.findViewById<ListView>(R.id.list)
        val title = activity.getString(R.string.options_open_page, activity.getString(R.string.settings_header_notifications))
        val row = (0 until list.adapter.count).first { list.adapter.getItem(it).toString().contains(title) }
        shadowOf(list).performItemClick(row)
        val started = shadowOf(activity).nextStartedActivity
        assertEquals(OptionsActivity::class.java.name, started.component?.className)
        assertEquals(OptionsActivity.Page.NOTIFICATIONS.name, started.getStringExtra(OptionsActivity.EXTRA_PAGE))

        // That page: its first row is Event notifications, an On/Off drop-down.
        val page = Robolectric.buildActivity(OptionsActivity::class.java, started).setup().visible().get()
        idle()
        assertEquals(0, page.findViewById<ListView>(R.id.list).selectedItemPosition)
        key(page, KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(2, latestDialog().listView.adapter.count)
        page.onBackPressed()
        assertTrue(page.isFinishing)
    }

    @Test fun `Back closes the list`() {
        val activity = Robolectric.buildActivity(OptionsActivity::class.java).setup().get()
        idle()
        assertFalse(activity.isFinishing)
        activity.onBackPressed()
        assertTrue(activity.isFinishing)
    }
}
