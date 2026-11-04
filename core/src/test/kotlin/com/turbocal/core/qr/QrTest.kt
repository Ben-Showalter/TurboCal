package com.turbocal.core.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class QrTest {
    // What tools/qr-generator.html makes: one complete feeds payload per code.
    private val payload = """{"version":1,"feeds":[""" +
        (1..3).joinToString(",") { """{"name":"Cal $it","url":"https://example.invalid/calendar/ical/abcdefghijklmnopqrstuvwxyz$it%40group.calendar.example/private-0123456789abcdef0123456789abcdef/basic.ics"}""" } +
        "]}"

    @Test fun `feeds payload parses to the import format`() {
        val p = QrPayload.parse(payload) as QrPayload.Feeds
        assertEquals(listOf("Cal 1", "Cal 2", "Cal 3"), p.file.feeds.map { it.name })
        assertEquals(0, p.file.skipped)
    }

    @Test fun `bad links inside a payload are counted, not fatal`() {
        val p = QrPayload.parse("""[{"name":"A","url":"ftp://example.invalid/x.ics"},{"name":"B","url":"webcal://example.invalid/b.ics"}]""") as QrPayload.Feeds
        assertEquals(listOf("https://example.invalid/b.ics"), p.file.feeds.map { it.url })
        assertEquals(1, p.file.skipped)
    }

    @Test fun `a single webcal link becomes https`() {
        assertEquals(QrPayload.Link("https://example.invalid/team.ics"), QrPayload.parse("  webcal://example.invalid/team.ics\n"))
    }

    @Test fun `anything else is not a calendar`() {
        for (t in listOf("", "hello world", "WIFI:S:home;T:WPA;P:secret;;", "tel:5551234", "{not json", """{"feeds":[]}""", "mailto:a@example.invalid")) {
            assertEquals(t, QrPayload.NotACalendar, QrPayload.parse(t))
        }
    }

    @Test fun `decodes a generated code from a camera-sized frame`() {
        val frame = frameWith(payload, rotate = false, noise = false)
        assertEquals(payload, QrDecoder().decode(frame, W, H))
    }

    @Test fun `decodes when rotated and noisy`() {
        val frame = frameWith(payload, rotate = true, noise = true)
        assertEquals(payload, QrDecoder().decode(frame, W, H))
    }

    @Test fun `empty frame gives null`() {
        assertNull(QrDecoder().decode(ByteArray(W * H) { 0x70 }, W, H))
    }

    @Test fun `payload fits the generator's size budget`() {
        // The generator packs at most 600 bytes per code so the phone's camera can read it.
        assertTrue(payload.toByteArray().size <= 600)
    }

    /** A 640×480 grey frame with the code drawn in the middle at 3 px per module. */
    private fun frameWith(text: String, rotate: Boolean, noise: Boolean): ByteArray {
        val hints = mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L, EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 4)
        val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
        val scale = 3
        val size = m.width * scale
        assertTrue("code too big for the test frame", size <= H)
        val frame = ByteArray(W * H) { 0x60 }
        val ox = (W - size) / 2
        val oy = (H - size) / 2
        val rnd = Random(7)
        for (y in 0 until size) for (x in 0 until size) {
            val (mx, my) = if (rotate) (y / scale) to (m.width - 1 - x / scale) else (x / scale) to (y / scale)
            var v = if (m.get(mx, my)) 30 else 220
            if (noise) v = (v + rnd.nextInt(61) - 30).coerceIn(0, 255)
            frame[(oy + y) * W + ox + x] = v.toByte()
        }
        return frame
    }

    private companion object {
        const val W = 640
        const val H = 480
    }
}
