package com.turbocal.core.qr

import com.turbocal.core.feeds.FeedImport
import com.turbocal.core.feeds.FeedUrl
import com.turbocal.core.feeds.ImportFile
import com.turbocal.core.feeds.ImportFormatException

/**
 * What a scanned QR code holds (AGENTS.md §7). `tools/qr-generator.html` makes codes in the
 * `turbocal_feeds.json` format; a code with one plain calendar link works too. The text is a
 * secret: never log it or keep it beyond the import.
 */
sealed class QrPayload {
    data class Feeds(val file: ImportFile) : QrPayload()
    data class Link(val url: String) : QrPayload()
    object NotACalendar : QrPayload()

    companion object {
        fun parse(text: String): QrPayload {
            val t = text.trim().removePrefix("﻿")
            if (t.startsWith("{") || t.startsWith("[")) {
                return try {
                    val file = FeedImport.parse(t)
                    if (file.feeds.isEmpty() && file.skipped == 0) NotACalendar else Feeds(file)
                } catch (e: ImportFormatException) {
                    NotACalendar
                }
            }
            if (t.contains(' ') || t.contains('\n')) return NotACalendar
            return FeedUrl.normalize(t)?.let { Link(it) } ?: NotACalendar
        }
    }
}
