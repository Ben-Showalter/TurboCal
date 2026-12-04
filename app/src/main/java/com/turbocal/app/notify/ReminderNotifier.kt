package com.turbocal.app.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import com.turbocal.app.R
import com.turbocal.app.data.Prefs
import com.turbocal.app.ui.reminders.ReminderListActivity
import com.turbocal.core.display.DisplayEvent
import com.turbocal.core.notify.ReminderGroup
import com.turbocal.core.notify.ReminderSettings
import com.turbocal.core.notify.ReminderText
import com.turbocal.core.notify.Reminders
import java.time.ZoneId

/**
 * Posts one notification per reminder group (events starting together are
 * wrapped into one), plus the outer-display card (guide docs/platform.md
 * "Outer display and LED"): the LED is enabled on the channel and with
 * setLights, and the notification and its card share one id so cancelling
 * matches posting.
 *
 * Round 10: every reminder opens the "Not done yet" list ([ReminderListActivity]),
 * which cancels the notification itself (the Kyocera launcher ignores autoCancel).
 * Events not completed get one "not done" repeat notification ([REPEAT_ID]),
 * replaced each time so the shade never fills up.
 */
class ReminderNotifier(private val context: Context, private val prefs: Prefs) {
    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        // Android never raises an existing channel's importance, so round 8's "max priority"
        // uses a new channel id and removes the first one.
        manager.deleteNotificationChannel(OLD_CHANNEL)
        // IMPORTANCE_HIGH is the highest an app can set (MAX is reserved for the system).
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.notify_channel), NotificationManager.IMPORTANCE_HIGH).apply {
            description = context.getString(R.string.notify_channel_desc)
            enableLights(true)
            lightColor = Color.BLUE
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun post(group: ReminderGroup, text: ReminderText) {
        val id = idFor(group.at.epochSecond)
        manager.notify(id, build(id, text))
        if (prefs.coverCards) CoverScreenNotifier.notify(context, id, text.cover)
    }

    /** The "not done" repeat: replaces the last one and the first reminders of the same events. */
    fun postRepeat(pending: List<DisplayEvent>, text: ReminderText, s: ReminderSettings, zone: ZoneId) {
        for (e in pending) cancel(idFor(Reminders.notifyAt(e, s, zone).epochSecond))
        manager.notify(REPEAT_ID, build(REPEAT_ID, text))
        if (prefs.coverCards) CoverScreenNotifier.notify(context, REPEAT_ID, text.cover)
    }

    fun cancelRepeat() = cancel(REPEAT_ID)

    /** A notification and its outer-display card, by id (the reminder list cancels what opened it). */
    fun cancel(id: Int) {
        manager.cancel(id)
        CoverScreenNotifier.cancel(context, id)
    }

    /**
     * Removes reminders that have nothing left to do: a first reminder whose events are all
     * completed (or past their day), and the repeat once nothing is pending.
     */
    fun tidy(events: List<DisplayEvent>, pending: List<DisplayEvent>, s: ReminderSettings, zone: ZoneId) {
        if (pending.isEmpty()) cancelRepeat()
        val open = pending.map { idFor(Reminders.notifyAt(it, s, zone).epochSecond) }.toSet()
        val known = events.map { idFor(Reminders.notifyAt(it, s, zone).epochSecond) }.toSet()
        val active = runCatching { manager.activeNotifications.map { it.id } }.getOrDefault(emptyList())
        for (id in active) if (id in known && id !in open && id != REPEAT_ID && id != TEST_ID) cancel(id)
    }

    /** Settings > Notifications > Send a test notification: real upcoming events, or a sample. */
    fun postTest(group: ReminderGroup?, text: ReminderText?) {
        val sample = text ?: ReminderText(
            context.getString(R.string.notify_test_title),
            context.getString(R.string.notify_test_text),
            emptyList(),
            context.getString(R.string.notify_test_title),
        )
        val id = TEST_ID
        manager.notify(id, build(id, sample))
        if (prefs.coverCards) CoverScreenNotifier.notify(context, id, sample.cover)
    }

    fun cancelCover(id: Int) = CoverScreenNotifier.cancel(context, id)

    /** A calendar view is open: the user has seen it, so stop the outer-display cards. */
    fun clearCovers() = CoverScreenNotifier.cancelAll(context)

    @Suppress("DEPRECATION") // Builder(Context), priority, defaults and setLights for API 24–25.
    private fun build(id: Int, text: ReminderText): Notification {
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, ReminderListActivity::class.java)
                .putExtra(ReminderListActivity.EXTRA_NOTIFICATION_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dismissed = PendingIntent.getBroadcast(
            context, id,
            Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_DISMISS).putExtra(ReminderReceiver.EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(context, CHANNEL) else Notification.Builder(context)
        builder.setSmallIcon(R.drawable.ic_stat_turbocal)
            .setContentTitle(text.title)
            .setContentText(text.text)
            .setContentIntent(open)
            .setDeleteIntent(dismissed)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setPriority(Notification.PRIORITY_MAX) // owner: max priority; channels decide on API 26+
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setShowWhen(true)
            .setLights(Color.BLUE, 1, 0)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setDefaults(Notification.DEFAULT_ALL)
        }
        if (text.lines.size > 1) {
            val style = Notification.InboxStyle().setBigContentTitle(text.title)
            text.lines.forEach { style.addLine(it) }
            builder.setStyle(style)
        }
        return builder.build()
    }

    companion object {
        const val CHANNEL = "event_starts_v2"
        private const val OLD_CHANNEL = "event_starts"
        private const val TEST_ID = 1
        /** The one "not done" repeat notification (round 10); minute ids are at least 2. */
        const val REPEAT_ID = Int.MAX_VALUE

        /** One id per reminder minute, shared with the outer-display card. */
        fun idFor(epochSecond: Long): Int = (epochSecond / 60 % Int.MAX_VALUE).toInt().coerceAtLeast(2)
    }
}
