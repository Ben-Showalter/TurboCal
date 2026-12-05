package com.turbocal.app.ui.settings

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import com.turbocal.app.R
import com.turbocal.app.data.AppTheme
import com.turbocal.app.data.CalendarView
import com.turbocal.app.data.FeedEntity
import com.turbocal.app.data.Prefs
import com.turbocal.app.notify.BackgroundAccess
import com.turbocal.app.sync.SyncScheduler
import com.turbocal.app.sync.SyncState
import com.turbocal.app.ui.base.CalendarActivity
import com.turbocal.app.ui.base.Key
import com.turbocal.app.ui.calendars.CalendarActionsActivity
import com.turbocal.app.ui.eventedit.KeypadPicker
import com.turbocal.app.ui.update.UpdateActivity
import com.turbocal.app.update.UpdateStatus
import com.turbocal.core.display.Formats
import com.turbocal.core.notify.Reminders
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/**
 * Options (owner, rounds 12 and 13): the list the Options key opens from every calendar view
 * (and `*`). The main page has:
 *  - View: a drop-down of the four views, with "Set default view…" at the bottom;
 *  - Calendars: each with an eye (OK shows or hides it; the Options key opens its own menu),
 *    then "+ Add calendar…";
 *  - Settings: Notifications ›, Sync ›, App ›, Advanced ›, each opening its own page
 *    ([Page], the same activity with [EXTRA_PAGE]).
 * Every setting opens a drop-down (a single-choice dialog) instead of changing on OK.
 * Section headers are disabled rows, so the D-pad skips them.
 */
class OptionsActivity : CalendarActionsActivity() {

    private sealed class Item {
        abstract val id: Long
        data class Header(val text: String, override val id: Long) : Item()

        /** A setting: OK opens its drop-down. */
        data class Choice(val key: String, val title: String, val value: String, override val id: Long) : Item()

        /** Does something on OK (Add calendar, Send a test, Software update…). */
        data class Action(val key: String, val title: String, val subtitle: String, override val id: Long) : Item()
        data class Calendar(val feed: FeedEntity, val status: String) : Item() {
            override val id get() = 1_000_000 + feed.id
        }
    }

    /** Which page this is (round 13): the main list, or one settings category. */
    enum class Page { MAIN, NOTIFICATIONS, SYNC, APP, ADVANCED }

    private val page: Page get() = Page.values().firstOrNull { it.name == intent.getStringExtra(EXTRA_PAGE) } ?: Page.MAIN

    private lateinit var list: ListView
    private val adapter = Adapter()
    private var feeds: List<FeedEntity> = emptyList()
    private var localCount = 0
    private var updateStatus: UpdateStatus = UpdateStatus.Idle
    private val formats by lazy { Formats(Locale.getDefault(), DateFormat.is24HourFormat(this)) }

    /** The calendar view that opened this list, if any (for "View"). */
    private val openedFrom: CalendarView? get() = CalendarView.values().firstOrNull { it.name == intent.getStringExtra(EXTRA_VIEW) }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        setTitleText(pageTitle(page))
        setSoftkeys(getString(R.string.key_select), "")
        list = findViewById(R.id.list)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ -> onItem(adapter.items[position]) }
        // The Options key means "this calendar's menu" on a calendar row and nothing elsewhere.
        list.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = updateSoftkeys()
            override fun onNothingSelected(parent: AdapterView<*>?) = updateSoftkeys()
        }

        val localCounts = graph.repository.feeds.flatMapLatest { all ->
            val local = all.firstOrNull { it.isLocal }
            if (local == null) flowOf(0) else graph.repository.localEventCount(local.id)
        }
        scope.launch {
            combine(graph.repository.feeds, localCounts, SyncState.running, graph.updates.state) { f, n, _, u ->
                State(f, n, u)
            }.collect { st ->
                feeds = st.feeds.sortedWith(compareBy({ !it.isLocal }, { it.name.lowercase() }))
                localCount = st.localCount
                updateStatus = st.update
                render()
            }
        }
        list.requestFocus()
    }

    override fun onResume() {
        super.onResume()
        // Back from the battery settings: refresh "Run in background".
        if (::list.isInitialized) render()
    }

    private data class State(val feeds: List<FeedEntity>, val localCount: Int, val update: UpdateStatus)

    private fun selectedItem(): Item? = adapter.items.getOrNull(list.selectedItemPosition)

    private fun updateSoftkeys() {
        val onCalendar = selectedItem() is Item.Calendar
        setSoftkeys(
            getString(if (onCalendar) R.string.key_show_hide else R.string.key_select),
            if (onCalendar) getString(R.string.key_edit) else "",
        )
    }

    private fun render() {
        val items = items()
        val selectedId = list.selectedItemId.takeIf { list.selectedItemPosition >= 0 }
        adapter.items = items
        adapter.notifyDataSetChanged()
        val index = selectedId?.let { id -> items.indexOfFirst { it.id == id } }?.takeIf { it >= 0 }
            ?: items.indexOfFirst { it !is Item.Header }.coerceAtLeast(0)
        list.setSelection(index)
        updateSoftkeys()
    }

    // --- The list ---

    private fun pageTitle(p: Page): String = getString(
        when (p) {
            Page.MAIN -> R.string.title_options
            Page.NOTIFICATIONS -> R.string.settings_header_notifications
            Page.SYNC -> R.string.settings_header_sync
            Page.APP -> R.string.settings_header_app
            Page.ADVANCED -> R.string.options_header_advanced
        },
    )

    private fun items(): List<Item> = when (page) {
        Page.MAIN -> mainItems()
        Page.NOTIFICATIONS -> notificationItems()
        Page.SYNC -> listOf(Item.Choice("interval", getString(R.string.settings_interval), Prefs.intervalLabel(graph.prefs.syncIntervalMinutes), 31))
        Page.APP -> listOf(Item.Choice("theme", getString(R.string.settings_theme), graph.prefs.theme.label, 41))
        Page.ADVANCED -> advancedItems()
    }

    private fun mainItems(): List<Item> {
        val p = graph.prefs
        val out = ArrayList<Item>()
        val current = openedFrom ?: p.startView
        // "opens on Week" only when the default differs from the view shown now.
        val viewValue = if (p.startView == current) current.label
        else current.label + " · " + getString(R.string.options_opens_on, p.startView.label)
        out += Item.Choice("view", getString(R.string.options_view), viewValue, 2)

        out += Item.Header(getString(R.string.settings_header_calendars), 10)
        feeds.forEach { out += Item.Calendar(it, calendarStatus(it)) }
        out += Item.Action("add", getString(R.string.calendars_add_row), "", 11)

        out += Item.Header(getString(R.string.options_header_settings), 20)
        val notify = if (p.notifyEnabled) getString(R.string.on) + " · " + leadLabel(p.notifyLeadMinutes) else getString(R.string.off)
        out += pageRow(Page.NOTIFICATIONS, notify, 21)
        out += pageRow(Page.SYNC, if (p.syncIntervalMinutes > 0) getString(R.string.options_sync_summary, Prefs.intervalLabel(p.syncIntervalMinutes)) else Prefs.intervalLabel(0), 22)
        out += pageRow(Page.APP, getString(R.string.options_theme_summary, p.theme.label), 23)
        val advanced = (updateStatus as? UpdateStatus.Available)?.let { getString(R.string.update_badge, it.info.tag) }
            ?: getString(R.string.options_advanced_summary)
        out += pageRow(Page.ADVANCED, advanced, 24)
        return out
    }

    private fun pageRow(target: Page, summary: String, id: Long) =
        Item.Action("page_" + target.name, getString(R.string.options_open_page, pageTitle(target)), summary, id)

    private fun notificationItems(): List<Item> {
        val p = graph.prefs
        val out = ArrayList<Item>()
        out += Item.Choice("notify_on", getString(R.string.notify_enabled), onOff(p.notifyEnabled), 21)
        if (p.notifyEnabled) {
            out += Item.Choice("notify_lead", getString(R.string.notify_lead), leadLabel(p.notifyLeadMinutes), 22)
            out += Item.Choice("notify_allday", getString(R.string.notify_allday), formats.time(allDayTime()), 23)
            out += Item.Choice("notify_repeat", getString(R.string.notify_repeat), repeatLabel(p.repeatMinutes), 24)
            out += Item.Choice("notify_cover", getString(R.string.notify_cover), onOff(p.coverCards), 25)
            out += Item.Action("notify_test", getString(R.string.notify_test), "", 26)
        }
        return out
    }

    private fun advancedItems(): List<Item> {
        val p = graph.prefs
        val out = ArrayList<Item>()
        out += Item.Action(
            "background", getString(R.string.background_row),
            getString(if (BackgroundAccess.isExempt(this)) R.string.background_allowed else R.string.background_not_allowed) +
                " · " + getString(R.string.background_why), 51,
        )
        out += Item.Choice("softkeys", getString(R.string.options_softkeys), softkeysLabel(p.softkeysSwapped), 52)
        val badge = (updateStatus as? UpdateStatus.Available)?.let { " · " + getString(R.string.update_badge, it.info.tag) } ?: ""
        out += Item.Action("update", getString(R.string.settings_update), getString(R.string.update_installed, graph.updates.currentVersion()) + badge, 53)
        out += Item.Action("keys", getString(R.string.menu_keys), "", 54)
        return out
    }

    private fun onOff(on: Boolean) = getString(if (on) R.string.on else R.string.off)

    private fun leadLabel(minutes: Int): String =
        if (minutes == 0) getString(R.string.notify_lead_at_start) else getString(R.string.notify_lead_before, minutes)

    private fun repeatLabel(minutes: Int): String =
        if (minutes == 0) getString(R.string.off) else getString(R.string.notify_repeat_every, minutes)

    private fun softkeysLabel(swapped: Boolean) = getString(if (swapped) R.string.options_softkeys_swapped else R.string.options_softkeys_normal)

    private fun allDayTime(): LocalTime = LocalTime.of(graph.prefs.allDayNotifyMinutes / 60, graph.prefs.allDayNotifyMinutes % 60)

    /** The eye says shown or hidden (owner, round 12), so the line under the name is just its status. */
    private fun calendarStatus(feed: FeedEntity): String =
        if (feed.isLocal) resources.getQuantityString(R.plurals.settings_local_count, localCount, localCount)
        else formats.feedStatus(true, feed.lastSuccessAt, feed.lastError, System.currentTimeMillis(), ZoneId.systemDefault())

    // --- OK on a row ---

    private fun onItem(item: Item) {
        val p = graph.prefs
        when (item) {
            is Item.Header -> Unit
            is Item.Calendar -> toggle(item.feed)
            is Item.Action -> when (item.key) {
                "add" -> addMenu()
                "notify_test" -> {
                    graph.reminders.sendTest()
                    toast(R.string.notify_test_sent)
                }
                "background" -> BackgroundAccess.request(this)
                "update" -> startActivity(Intent(this, UpdateActivity::class.java))
                "keys" -> AlertDialog.Builder(this).setMessage(R.string.keys_help).setPositiveButton(android.R.string.ok, null).show()
                else -> if (item.key.startsWith("page_")) openPage(Page.valueOf(item.key.removePrefix("page_")))
            }
            is Item.Choice -> when (item.key) {
                // The four views, then "Set default view…" (owner, round 13).
                "view" -> {
                    val views = CalendarView.values()
                    choose(item.title, views.map { it.label } + getString(R.string.options_set_default), (openedFrom ?: p.startView).ordinal) {
                        if (it < views.size) switchView(views[it]) else chooseDefaultView()
                    }
                }
                "notify_on" -> chooseOnOff(item.title, p.notifyEnabled) {
                    p.notifyEnabled = it
                    notifyChanged()
                }
                "notify_lead" -> choose(item.title, Reminders.LEAD_CHOICES.map(::leadLabel), Reminders.LEAD_CHOICES.indexOf(p.notifyLeadMinutes)) {
                    p.notifyLeadMinutes = Reminders.LEAD_CHOICES[it]
                    notifyChanged()
                }
                // A time has too many values for a list: the keypad time picker is its drop-down.
                "notify_allday" -> KeypadPicker.pickTime(this, getString(R.string.picker_allday_time), allDayTime(), null) {
                    p.allDayNotifyMinutes = it.hour * 60 + it.minute
                    notifyChanged()
                }
                "notify_repeat" -> choose(item.title, Reminders.REPEAT_CHOICES.map(::repeatLabel), Reminders.REPEAT_CHOICES.indexOf(p.repeatMinutes)) {
                    p.repeatMinutes = Reminders.REPEAT_CHOICES[it]
                    notifyChanged()
                }
                "notify_cover" -> chooseOnOff(item.title, p.coverCards) {
                    p.coverCards = it
                    render()
                }
                "interval" -> choose(item.title, Prefs.INTERVAL_CHOICES.map { Prefs.intervalLabel(it) }, Prefs.INTERVAL_CHOICES.indexOf(p.syncIntervalMinutes)) {
                    p.syncIntervalMinutes = Prefs.INTERVAL_CHOICES[it]
                    SyncScheduler.schedulePeriodic(this, Prefs.INTERVAL_CHOICES[it])
                    render()
                }
                "theme" -> choose(item.title, AppTheme.values().map { it.label }, p.theme.ordinal) {
                    p.theme = AppTheme.values()[it]
                    recreate() // this screen now; the screens underneath repaint when they resume
                }
                "softkeys" -> choose(item.title, listOf(softkeysLabel(false), softkeysLabel(true)), if (p.softkeysSwapped) 1 else 0) {
                    p.softkeysSwapped = it == 1
                    render() // re-places this screen's labels; the others do on resume
                }
            }
        }
    }

    /** OK on a calendar: show or hide it. Hidden calendars keep syncing, so showing one again is instant. */
    private fun toggle(feed: FeedEntity) {
        scope.launch { graph.repository.setEnabled(feed.id, !feed.enabled) }
        toast(if (feed.enabled) R.string.toast_hidden else R.string.toast_shown)
    }

    /** "Set default view…": the view the app opens on. */
    private fun chooseDefaultView() {
        val p = graph.prefs
        choose(getString(R.string.options_default_view), CalendarView.values().map { it.label }, p.startView.ordinal) {
            p.startView = CalendarView.values()[it]
            render()
        }
    }

    /** A settings category's own page; Back returns here. */
    private fun openPage(target: Page) {
        startActivity(Intent(this, OptionsActivity::class.java).putExtras(intent).putExtra(EXTRA_PAGE, target.name))
    }

    /** View: the chosen view on the date the list was opened from. */
    private fun switchView(target: CalendarView) {
        val date = CalendarActivity.dateFrom(intent, LocalDate.now())
        startActivity(
            CalendarActivity.intentFor(this, CalendarActivity.classFor(target), date)
                .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_NO_ANIMATION),
        )
        overridePendingTransition(0, 0)
        finish()
    }

    /** Any notification setting changed: redraw and move the alarm. */
    private fun notifyChanged() {
        render()
        graph.reminders.rescheduleAsync()
    }

    /** The drop-down: every choice listed, the current one checked and focused; picking closes it. */
    private fun choose(title: String, labels: List<String>, current: Int, onPick: (Int) -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(labels.toTypedArray(), current.coerceAtLeast(0)) { d, which ->
                d.dismiss()
                if (which != current) onPick(which)
            }
            .show()
    }

    private fun chooseOnOff(title: String, on: Boolean, onPick: (Boolean) -> Unit) =
        choose(title, listOf(getString(R.string.on), getString(R.string.off)), if (on) 0 else 1) { onPick(it == 0) }

    /** On a calendar row: that calendar's menu (edit, sync or export, delete). */
    override fun onOptionsKey() {
        (selectedItem() as? Item.Calendar)?.let { calendarMenu(it.feed) }
    }

    /** 0 still syncs from here. */
    override fun onKey(key: Key): Boolean = when (key) {
        Key.SYNC -> {
            CalendarActivity.syncNow(this)
            true
        }
        else -> false
    }

    private inner class Adapter : BaseAdapter() {
        var items: List<Item> = emptyList()
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = items[position].id
        override fun hasStableIds() = true
        override fun areAllItemsEnabled() = false
        override fun isEnabled(position: Int) = items[position] !is Item.Header
        override fun getViewTypeCount() = 2
        override fun getItemViewType(position: Int) = if (items[position] is Item.Header) 0 else 1

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val item = items[position]
            if (item is Item.Header) {
                val v = (convertView ?: layoutInflater.inflate(R.layout.row_header, parent, false)) as TextView
                v.text = item.text
                return v
            }
            val v = convertView ?: layoutInflater.inflate(R.layout.row_setting, parent, false)
            val bar = v.findViewById<View>(R.id.color_bar)
            val title = v.findViewById<TextView>(R.id.title)
            val sub = v.findViewById<TextView>(R.id.subtitle)
            val eye = v.findViewById<ImageView>(R.id.eye)
            bar.visibility = View.INVISIBLE
            eye.visibility = View.GONE
            title.setTextColor(themeColor(R.attr.tcTextPrimary))
            sub.setTextColor(themeColor(R.attr.tcTextSecondary))
            when (item) {
                is Item.Choice -> {
                    title.text = item.title
                    // "▼": this row opens a drop-down (round 12).
                    sub.text = getString(R.string.options_value, item.value)
                    sub.visibility = View.VISIBLE
                }
                is Item.Action -> {
                    title.text = item.title
                    sub.text = item.subtitle
                    sub.visibility = if (item.subtitle.isEmpty()) View.GONE else View.VISIBLE
                }
                is Item.Calendar -> {
                    val feed = item.feed
                    bar.visibility = View.VISIBLE
                    bar.setBackgroundColor(calendarColor(feed.color))
                    title.text = feed.name
                    if (!feed.enabled) title.setTextColor(themeColor(R.attr.tcTextSecondary))
                    sub.text = item.status
                    sub.visibility = View.VISIBLE
                    if (feed.enabled && !feed.isLocal && feed.lastError != null) sub.setTextColor(themeColor(R.attr.tcError))
                    // An eye instead of the word "Shown"/"Hidden" (owner, round 12).
                    eye.visibility = View.VISIBLE
                    eye.setImageResource(if (feed.enabled) R.drawable.ic_eye else R.drawable.ic_eye_off)
                    eye.setColorFilter(themeColor(if (feed.enabled) R.attr.tcAccentText else R.attr.tcTextSecondary))
                    eye.contentDescription = getString(if (feed.enabled) R.string.toast_shown else R.string.toast_hidden)
                }
                is Item.Header -> Unit
            }
            return v
        }
    }

    companion object {
        /** The calendar view that opened Options (CalendarView name). */
        const val EXTRA_VIEW = "view"

        /** Which [Page] to show (round 13); missing means the main list. */
        const val EXTRA_PAGE = "page"
    }
}
