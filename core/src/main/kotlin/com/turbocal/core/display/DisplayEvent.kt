package com.turbocal.core.display

import com.turbocal.core.model.EventTime

/** A stored instance joined with its calendar, as every screen sees it. */
data class DisplayEvent(
    val id: Long,
    val feedId: Long,
    val feedName: String,
    val color: Int,
    val title: String,
    val location: String,
    val description: String,
    val time: EventTime,
    /** The event's UID; with [feedId] and the instance start it names a completion (round 10). */
    val uid: String = "",
    /** Completed from its reminder (owner, round 10): saved on the phone only, never sent to a feed. */
    val completed: Boolean = false,
) {
    /** The instance's identity across syncs: rows are rebuilt, but feed + UID + start stay. */
    val completionKey: CompletionKey get() = CompletionKey(feedId, uid, time.startKey)
}

data class CompletionKey(val feedId: Long, val uid: String, val startKey: Long)
