@file:Suppress("DEPRECATION") // android.hardware.Camera: the one camera API that behaves the same on API 24-34 and Kyocera's HAL.

package com.turbocal.app.ui.scan

import android.Manifest
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Camera
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import com.turbocal.app.R
import com.turbocal.app.ui.base.FlipBaseActivity
import com.turbocal.core.qr.QrDecoder
import java.util.concurrent.Executors

/**
 * Calendars > Add > Scan QR code (AGENTS.md §7). Shows the back camera and decodes
 * preview frames until it finds a QR code, then returns its text as [EXTRA_TEXT].
 * The text is a secret (calendar links): it is never logged or stored here.
 *
 * Keys: OK toggles the light (when the phone has one), the right soft key or Back cancels.
 * The caller asks for the CAMERA permission before opening this screen.
 */
class ScanQrActivity : FlipBaseActivity(), SurfaceHolder.Callback {

    private lateinit var preview: SurfaceView
    private var camera: Camera? = null
    private var previewWidth = 0
    private var previewHeight = 0
    private var surfaceReady = false
    private var resumed = false
    private var torchOn = false
    private var hasTorch = false

    /** Frames are decoded one at a time on this thread; frames arriving meanwhile are not requested. */
    private val decodeThread = Executors.newSingleThreadExecutor()
    private val decoder = QrDecoder()
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var found = false

    private val refocus = object : Runnable {
        override fun run() {
            val cam = camera ?: return
            try {
                cam.autoFocus { _, _ -> }
            } catch (e: RuntimeException) {
                // focusing while the preview stops; the next round retries
            }
            main.postDelayed(this, AUTOFOCUS_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_scan)
        setTitleText(getString(R.string.title_scan))
        setStatusText(getString(R.string.scan_hint))
        setSoftkeys("", "", getString(R.string.cancel))
        preview = findViewById(R.id.preview)
        preview.holder.addCallback(this)
        findViewById<View>(R.id.preview_frame).apply {
            setOnClickListener { toggleTorch() }
            requestFocus()
        }
    }

    override fun onResume() {
        super.onResume()
        if (recreating) return
        resumed = true
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            finish() // the caller explains how to allow it
            return
        }
        if (surfaceReady) startCamera()
    }

    override fun onPause() {
        resumed = false
        stopCamera()
        super.onPause()
    }

    override fun onDestroy() {
        decodeThread.shutdownNow()
        super.onDestroy()
    }

    override fun onOptionsKey() = cancel()

    private fun cancel() {
        setResult(RESULT_CANCELED)
        finish()
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        surfaceReady = true
        if (resumed) startCamera()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceReady = false
        stopCamera()
    }

    private fun startCamera() {
        if (camera != null || found) return
        val cam = try {
            openBackCamera()
        } catch (e: RuntimeException) {
            Log.w(TAG, "camera open failed: ${e.javaClass.simpleName}")
            null
        }
        if (cam == null) {
            showCameraFailed()
            return
        }
        camera = cam
        try {
            val params = cam.parameters
            val size = pickPreviewSize(params.supportedPreviewSizes)
            params.setPreviewSize(size.width, size.height)
            previewWidth = size.width
            previewHeight = size.height
            val modes = params.supportedFocusModes.orEmpty()
            val continuous = Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE in modes
            when {
                continuous -> params.focusMode = Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
                Camera.Parameters.FOCUS_MODE_AUTO in modes -> params.focusMode = Camera.Parameters.FOCUS_MODE_AUTO
            }
            hasTorch = Camera.Parameters.FLASH_MODE_TORCH in params.supportedFlashModes.orEmpty()
            if (hasTorch) params.flashMode = if (torchOn) Camera.Parameters.FLASH_MODE_TORCH else Camera.Parameters.FLASH_MODE_OFF
            cam.parameters = params
            cam.setDisplayOrientation(displayOrientation())
            cam.setPreviewDisplay(preview.holder)
            cam.startPreview()
            if (!continuous && Camera.Parameters.FOCUS_MODE_AUTO in modes) main.post(refocus)
            setSoftkeys("", if (hasTorch) getString(R.string.scan_key_light) else "", getString(R.string.cancel))
            requestFrame()
        } catch (e: Exception) {
            Log.w(TAG, "camera start failed: ${e.javaClass.simpleName}")
            stopCamera()
            showCameraFailed()
        }
    }

    private fun stopCamera() {
        main.removeCallbacks(refocus)
        val cam = camera ?: return
        camera = null
        try {
            cam.setPreviewCallback(null)
            cam.stopPreview()
        } catch (e: RuntimeException) {
            // already stopped
        }
        cam.release()
    }

    private fun openBackCamera(): Camera? {
        val info = Camera.CameraInfo()
        for (i in 0 until Camera.getNumberOfCameras()) {
            Camera.getCameraInfo(i, info)
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) return Camera.open(i)
        }
        return if (Camera.getNumberOfCameras() > 0) Camera.open(0) else null
    }

    /** About 640×480: enough detail for a dense code, small enough to decode quickly on a Snapdragon 215. */
    private fun pickPreviewSize(sizes: List<Camera.Size>): Camera.Size =
        sizes.filter { it.width * it.height <= 1280 * 720 }
            .minByOrNull { Math.abs(it.width * it.height - 640 * 480) }
            ?: sizes.minByOrNull { it.width * it.height }!!

    private fun displayOrientation(): Int {
        val info = Camera.CameraInfo()
        val id = (0 until Camera.getNumberOfCameras()).firstOrNull {
            Camera.getCameraInfo(it, info)
            info.facing == Camera.CameraInfo.CAMERA_FACING_BACK
        } ?: 0
        Camera.getCameraInfo(id, info)
        val degrees = when (windowManager.defaultDisplay.rotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        return (info.orientation - degrees + 360) % 360
    }

    private fun requestFrame() {
        val cam = camera ?: return
        if (found) return
        try {
            cam.setOneShotPreviewCallback { data, _ -> onFrame(data) }
        } catch (e: RuntimeException) {
            // camera released meanwhile
        }
    }

    private fun onFrame(data: ByteArray?) {
        val w = previewWidth
        val h = previewHeight
        if (data == null || data.size < w * h || found || decodeThread.isShutdown) {
            requestFrame()
            return
        }
        decodeThread.execute {
            val text = try {
                decoder.decode(data, w, h)
            } catch (e: RuntimeException) {
                null
            }
            main.post { if (text != null) onFound(text) else requestFrame() }
        }
    }

    private fun onFound(text: String) {
        if (found || isFinishing) return
        found = true
        stopCamera()
        buzz()
        setResult(RESULT_OK, Intent().putExtra(EXTRA_TEXT, text))
        finish()
    }

    private fun toggleTorch() {
        val cam = camera ?: return
        if (!hasTorch) return
        torchOn = !torchOn
        try {
            cam.parameters = cam.parameters.apply {
                flashMode = if (torchOn) Camera.Parameters.FLASH_MODE_TORCH else Camera.Parameters.FLASH_MODE_OFF
            }
        } catch (e: RuntimeException) {
            torchOn = false
        }
    }

    private fun buzz() {
        val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(80, VibrationEffect.DEFAULT_AMPLITUDE)) else v.vibrate(80)
    }

    private fun showCameraFailed() {
        if (isFinishing) return
        val dialog = AlertDialog.Builder(this)
            .setMessage(R.string.scan_camera_failed)
            .setPositiveButton(R.string.scan_retry) { _, _ -> if (resumed && surfaceReady) startCamera() }
            .setNegativeButton(R.string.cancel) { _, _ -> cancel() }
            .setOnCancelListener { cancel() }
            .show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.requestFocus()
    }

    companion object {
        const val EXTRA_TEXT = "text"
        private const val TAG = "TurboCalScan"
        private const val AUTOFOCUS_MS = 2000L
    }
}
