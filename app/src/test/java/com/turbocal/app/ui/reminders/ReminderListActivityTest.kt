package com.turbocal.app.ui.reminders

import android.view.KeyEvent
import com.turbocal.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** AGENTS.md §6: the new screen's keys. Focus starts on the list and Back always leaves. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderListActivityTest {
    @Test fun `focus starts on the list and Back leaves`() {
        val activity = Robolectric.buildActivity(ReminderListActivity::class.java).setup().get()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertNotNull(activity.currentFocus)
        assertEquals(R.id.list, activity.currentFocus!!.id)
        assertFalse(activity.isFinishing)
        activity.onBackPressed()
        assertTrue(activity.isFinishing)
    }

    @Test fun `nothing pending shows a selectable All done row`() {
        val activity = Robolectric.buildActivity(ReminderListActivity::class.java).setup().get()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val list = activity.findViewById<android.widget.ListView>(R.id.list)
        assertEquals(1, list.adapter.count)
        assertTrue(list.adapter.isEnabled(0))
        // The soft keys never trap: Options opens a dialog, the left key with nothing selected does nothing.
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SOFT_LEFT))
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SOFT_LEFT))
        assertFalse(activity.isFinishing)
    }
}
