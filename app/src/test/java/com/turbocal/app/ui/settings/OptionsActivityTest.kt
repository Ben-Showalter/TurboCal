package com.turbocal.app.ui.settings

import android.app.AlertDialog
import android.os.Looper
import android.view.KeyEvent
import android.widget.ListView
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
import org.robolectric.shadows.ShadowAlertDialog

/** Round 12: the one Options list. Headers are skipped, settings open a drop-down, Back leaves. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OptionsActivityTest {
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun key(activity: OptionsActivity, code: Int) {
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        idle()
    }

    @Test fun `focus starts on View, never lands on a header, and walks the whole list`() {
        val activity = Robolectric.buildActivity(OptionsActivity::class.java).setup().visible().get()
        idle()
        val list = activity.findViewById<ListView>(R.id.list)
        assertEquals(R.id.list, activity.currentFocus?.id)
        assertEquals(1, list.selectedItemPosition) // row 0 is the "View" header
        repeat(list.adapter.count + 2) {
            key(activity, KeyEvent.KEYCODE_DPAD_DOWN)
            assertTrue(list.adapter.isEnabled(list.selectedItemPosition))
            assertEquals(R.id.list, activity.currentFocus?.id)
        }
        assertEquals(list.adapter.count - 1, list.selectedItemPosition) // no wrap at the end
    }

    @Test fun `OK on a setting opens a drop-down instead of changing it`() {
        val activity = Robolectric.buildActivity(OptionsActivity::class.java).setup().visible().get()
        idle()
        key(activity, KeyEvent.KEYCODE_DPAD_CENTER)
        val dialog = ShadowAlertDialog.getLatestAlertDialog() as AlertDialog?
        assertNotNull(dialog)
        assertTrue(dialog!!.isShowing)
        assertEquals(4, dialog.listView.adapter.count) // Month, Week, Day, Agenda
    }

    @Test fun `Back closes the list`() {
        val activity = Robolectric.buildActivity(OptionsActivity::class.java).setup().get()
        idle()
        assertFalse(activity.isFinishing)
        activity.onBackPressed()
        assertTrue(activity.isFinishing)
    }
}
