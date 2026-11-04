package com.turbocal.app.ui.scan

import android.Manifest
import android.app.Activity
import android.app.Application
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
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

/** AGENTS.md §6: a new screen gets a key test. Focus is never null and the keypad can always leave. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScanQrActivityTest {
    private fun grantCamera() =
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.CAMERA)

    @Test fun `focus starts on the preview and the right soft key cancels`() {
        grantCamera()
        val activity = Robolectric.buildActivity(ScanQrActivity::class.java).setup().get()
        assertFalse(activity.isFinishing)
        assertNotNull(activity.currentFocus)
        assertEquals(R.id.preview_frame, activity.currentFocus!!.id)

        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SOFT_RIGHT))
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SOFT_RIGHT))
        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
    }

    @Test fun `9 is the Cancel alias`() {
        grantCamera()
        val activity = Robolectric.buildActivity(ScanQrActivity::class.java).setup().get()
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_9))
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_9))
        assertTrue(activity.isFinishing)
    }

    @Test fun `without camera permission it closes instead of showing a dead preview`() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).denyPermissions(Manifest.permission.CAMERA)
        val activity = Robolectric.buildActivity(ScanQrActivity::class.java).setup().get()
        assertTrue(activity.isFinishing)
    }
}
