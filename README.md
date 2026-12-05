# TurboCal

A **calendar for keypad flip phones**. It subscribes to iCalendar (`.ics`) links from Google
Calendar, Outlook.com, Teamup or any other service (read-only). It also has its own **"On this
phone"** calendar you can add events to with the keypad. Everything is kept in a local database
so it works offline, in a dark or light theme. No touchscreen, Google account or Play services
needed.

- **Reference phone:** Kyocera DuraXV Extreme **E4810** (2.6″, 240×320, D-pad + soft keys).
  Android version: *to be confirmed with `adb shell getprop ro.build.version.release`*.
- **Status:** pre-release. ICS feeds tested on the E4810; round 2 (themes, Week view, phone
  calendar) not yet tested on the phone.
- **Data sources:** only the `.ics` links you add, plus GitHub Releases for app updates.

Built to the [flip-phone guide](https://github.com/Ben-Showalter/Flip-DumbPhoneGuide). Contributors
and AI agents: read [AGENTS.md](AGENTS.md) first.

## Views

Four views: **Month → Week → Day → Agenda**. Press `#` for the next one, or pick one in
Options → **View**. TurboCal opens on **Month**, on today. To open on another view, press
Options → **View** → **Set default view…**.

- **Month:** each day shows its number with up to 3 coloured dots, one per event, in its
  calendar's colour. The selected day is a filled teal square; today is a bold, underlined
  number. Under the grid you see the selected day's events, one per line (time and title).
  That area always has room for at least 3 and grows to at most 5; with more than 5 events
  the last line says "+N more – OK opens the day".
- **Week:** titled "This week", "Next week" or "Last week" (otherwise the dates); the seven
  days of the week (starting on your locale's first weekday), including empty days.
- **Day:** one day. The top row is **+ Add event** (OK adds an event on that day); then
  all-day events, then the rest.
- **Agenda:** every day that has events, opening on today. The title shows the month.

In Week and Agenda the date runs down the left ("FRI" over "4"; today is in a teal circle).
Each event shows its title, with the time and place underneath. The top line shows the screen
title and when the calendars last synced.

## Keys

| Key | Does |
|---|---|
| **Right soft key** (or `9`, or MENU) | **Options**: in a view, opens the Options list (calendars and settings); elsewhere, that screen's menu |
| **Left soft key** (or `7`) | Nothing (see *Swap the soft keys* below) |
| `#` | Next view: Month → Week → Day → Agenda → Month |
| OK | Open the selected event or day |
| D-pad up/down | Move |
| D-pad left/right | Previous/next day (in Month it wraps to the next or previous week) |
| `1` / `3` | Previous / next month (Month), week (Week) or day (Day, Agenda) |
| `5` | Jump to today |
| `0` | Sync now |
| `*` | The Options list |
| Back / Clear | Back to the previous screen, including the previous view |
| End | Go to the phone's home screen |

In a text field the keys type, and Clear deletes a character.

**Swap the soft keys:** Options → Advanced → **Soft keys** → "Options on the left, Back on the
right". Then the left soft key (or `7`) is Options and the right soft key (or `9`) is Back.
MENU is always Options.

## Notifications

TurboCal reminds you before events start. It is **on by default, 5 minutes before**.

- Events that start together come as **one notification** listing all of them, e.g.
  "3 events in 5 min".
- All-day events notify on their first day at **8:00 AM** (you can change the time).
- With the flip closed, the reminder also shows on the **outer display** with the time in front,
  scrolling if it's long ("9:25 AM · Dentist in 5 min"). It shows again each time you close the
  flip, until you open TurboCal or clear the notification.
- Hidden calendars don't notify.

### Completing a reminder

Opening any TurboCal notification opens **Not done yet**: every event that has reminded you
today and isn't done, e.g. "Dentist · past 2 hr". Opening it also clears the notification.

- Press **OK** on an event, then choose **Complete**, or **Leave it** to be reminded again.
- Options has **Complete** (the selected event), **Complete all**, **Open event** and
  **Open day**.
- If you leave an event, TurboCal reminds you again **every 15 minutes** ("Dentist · past 2 hr")
  until you complete it or the day ends. All the events still open come in one notification.
- Completed events show a **✓** in grey in the Day, Week and Agenda views and under the month
  grid. To undo, open the event, press Options, then **Mark not done**.
- Completing is saved only on the phone. Nothing is sent to Google or Outlook.

Options → **Notifications** (OK on a row opens a list to choose from):

| Row | Does |
|---|---|
| Event notifications | On / Off |
| Notify | When the event starts, or 5 / 10 / 15 / 30 min before |
| All-day events at | Opens the time picker |
| Repeat if not done | Off, or every 5 / 10 / 15 / 30 / 60 min (15 by default), until the event is completed or the day ends |
| Outer display | On / Off |
| Send a test notification | Checks sound, vibration, light and the outer display now |

Sound and vibration follow the phone's settings for TurboCal's "Event starts" notifications.

## Options

The right soft key (or `*`) in any view opens the Options list. Every setting shows its value
with ▼; **OK opens a list to choose from**, so nothing changes by accident.

- **View:** Month, Week, Day or Agenda (switch now). The last choice, **Set default view…**,
  picks the view TurboCal opens on.
- **Calendars:** every calendar with its status. An **eye** means it is shown, a
  **crossed-out eye** that it is hidden. **OK** shows or hides it (hidden calendars keep
  syncing, so showing one again is instant). **Options** on a calendar: Edit (rename or
  recolour), Sync now (or Export, for the phone calendar), Delete. The last row,
  **+ Add calendar…**, scans a QR code, imports feeds from a file, takes a typed link, or
  imports an .ics file into the phone calendar.
- **Settings:** each category is one row that opens its own page (Back returns):
- **Notifications ›:** see above.
- **Sync ›:** how often to sync in the background. `0` syncs now from any view.
- **App ›:** Theme (Light or Dark; Light is the default).
- **Advanced ›:**
  - **Run in background** lets reminders and sync run without the battery saver delaying
    them. TurboCal asks once on first start; if the phone shows a list instead, find
    TurboCal, press OK, choose **Don't optimize**, then press Back.
  - **Soft keys:** swap Options to the left with Back on the right.
  - **Software update**, **Key help**.

## The "On this phone" calendar

In Day view, **+ Add event** (the top row) adds an event on that day. From Month, Week or
Agenda, press OK on a day to open it first. Every field works with the keypad:

| Row | Keys |
|---|---|
| Title, Location, Notes | type with the phone's keyboard |
| All day | OK switches it on/off |
| Starts / Ends (dates) | OK or type a number: opens the date picker · left/right: one day |
| At / Until (times) | OK or type a number: opens the time picker · left/right: 15 minutes |
| Repeat | left/right: doesn't repeat, every day, week, month, year |

In the pickers, type the numbers: for example `1105` then `2026` for Nov 5, 2026, or `930`
then `7` for 9:30 PM (`2` = AM, `7` = PM, like the letters on those keys). Left/right move
between fields, up/down change one, OK sets it, and Clear deletes a digit or closes the picker.
Moving the start moves the end with it. Press **Save**: there's one right under the title and
one at the bottom. D-pad down always moves out of a text field, so both are reachable.

Open a phone event to change it: Options gives **Edit**, **Delete this
one** (for repeating events) or **Delete**. Editing a repeating event changes every repeat.
Times follow the phone's clock, so 9:00 stays 9:00 if you change time zone.

**Back it up:** phone events live only in TurboCal. Uninstalling it (for example, to switch
from a debug build to a release build) deletes them. Before that, in Options → Calendars select "On this phone", press Options →
**Export phone calendar**, then:

```bash
adb pull /sdcard/Android/data/com.turbocal.app/files/turbocal_local.ics
# later, after reinstalling and opening TurboCal once:
adb push turbocal_local.ics /sdcard/Android/data/com.turbocal.app/files/turbocal_local.ics
```

Then Options → **+ Add calendar…** → **Import .ics into phone calendar**. This works with any `.ics`
file named `turbocal_local.ics` (also from `Download/`). Changed single occurrences in an
imported file are skipped and counted.

## Getting your calendar's ICS link

Each link is **private**: anyone with it can read that calendar. Treat it like a password.
Menu names change over time; if one has moved, look for "iCal", "ICS" or "publish".

**Google Calendar** (on a computer, at calendar.google.com)
1. Settings (gear) → *Settings for my calendars* → pick the calendar.
2. *Integrate calendar* → **Secret address in iCal format** → copy it (ends in `basic.ics`).

**Outlook.com** (at outlook.live.com)
1. Settings (gear) → *Calendar* → *Shared calendars* → **Publish a calendar**.
2. Pick the calendar and *Can view all details* → *Publish*.
3. Copy the **ICS** link (not the HTML one).

**Teamup**
1. Open the calendar → *Settings* → *Sharing*.
2. Create or pick a link with read-only access → copy its **iCalendar feed** URL
   (`https://ics.teamup.com/feed/…`).

`webcal://` links work too; TurboCal turns them into `https://`.

## Adding calendars

Typing a 100-character link on a keypad is painful. The quickest way is to scan QR codes; a
file works too.

### Scan a QR code (quickest)

1. On a computer, download [`tools/qr-generator.html`](tools/qr-generator.html) from this
   repository (on GitHub: open it, then **Download raw file**) and open it in a browser.
   It works offline: it sends nothing and saves nothing.
2. Type a name and paste the link for each calendar (**+ Add calendar** for more rows), then
   press **Make QR codes**. Several calendars fit in one code; a long list makes a few codes.
3. On the phone: Options → **+ Add calendar…** → **Scan QR code**. The first time, choose
   **Allow** for the camera.
4. Point the camera at the code on the computer screen, about a hand's width away, until the
   phone buzzes. It says "Imported N…". If there is another code, press OK on **Scan next code**.
   In the dark, OK turns the light on.
5. Close the page on the computer: anyone who sees the codes can read your calendars.

Scanning the same code again updates those calendars instead of adding duplicates. A QR code
with a single calendar link (`https://…` or `webcal://…`) also works: TurboCal opens the
calendar editor with the link filled in, for you to name it and press Save.

### Import from a file

Put the links in a file on your computer.
Copy this into a text editor and use one line per calendar. Paste each link between the
quotes, and put a comma after every line except the last. Save the file as exactly
`turbocal_feeds.json`:

```json
{
  "version": 1,
  "feeds": [
    { "name": "Family", "url": "https://calendar.google.com/calendar/ical/…/basic.ics", "color": "#64B5F6" },
    { "name": "Work",   "url": "https://outlook.office365.com/owa/calendar/…/calendar.ics" },
    { "name": "Club",   "url": "https://ics.teamup.com/feed/…/0.ics", "enabled": false }
  ]
}
```

- `name` and `url` are needed; `color` (`#RRGGBB`) and `enabled` (default `true`) are optional.
  Without a colour, each calendar gets the next one from the palette (teal, blue, amber, red,
  green, purple, orange, pink).
- Importing again **updates** calendars with the same link (name, colour, on/off) instead of
  adding duplicates. Entries with a bad link are skipped and counted.

**No SD card needed.** `/sdcard` is Android's name for the phone's own internal storage.

**Without adb (USB cable):**
1. Plug the phone into the computer and choose **File transfer** on the phone.
2. On the computer, open the phone's **Internal storage → Download** folder.
3. Drop `turbocal_feeds.json` there.

**With adb**, use either command. Use the first one if the phone is on Android 10 or later.

```bash
# no permission needed (open TurboCal once first, so the folder exists)
adb push turbocal_feeds.json /sdcard/Android/data/com.turbocal.app/files/turbocal_feeds.json

# or the Download folder (TurboCal asks for storage access on Android 9 and older)
adb push turbocal_feeds.json /sdcard/Download/turbocal_feeds.json
```

On the phone: Options → **+ Add calendar…** → **Import feeds from file**. If it asks for storage access,
move to **Allow** and press OK. When it says "Imported N…", leave the focus on **Delete** and
press OK to remove the file: it contains your private links. `turbocal_feeds*.json` is in
`.gitignore`; never commit it.

### Type a link

Options → **+ Add calendar…** → **Type a calendar link**. Type the name and link with the phone's keyboard.
Move down to the **Color** row and use left/right to change it. **Enabled** toggles with OK.
Then move to **Save** and press OK.

## Sync

- Background sync every 30 minutes by default (Options → Sync → *Sync every*: 15 min to 6 h,
  or manual only). It only runs with a connection, and it sends `ETag`/`If-Modified-Since` so unchanged
  feeds aren't downloaded again.
- `0` syncs now. Right after a clean sync it answers "Already up to date - try again in about
  N min" instead.
- Events are expanded from 60 days back to a year ahead. A feed that fails keeps its last good
  events. Its row in Options → Calendars shows the error in plain words, e.g. "Error: No connection · last good
  10:42 AM".
- Google refreshes its secret ICS link on its own schedule (often every few hours). A change you
  make in Google Calendar can take that long to reach any app that subscribes by link.

## Build and install

You need Android Studio (or a JDK 17+ and the Android SDK) and `adb`.

```bash
adb shell getprop ro.build.version.release   # Android version of the connected phone
adb shell getprop ro.build.version.sdk       # API level; minSdk is 24

./gradlew test :app:assembleDebug
adb install -r app/build/outputs/apk/debug/TurboCal-0.1.0-debug.apk
```

On a machine with only a JDK (no Android SDK), the parser and the other pure-Kotlin logic still
build and test:

```bash
./gradlew -Pturbocal.jvmOnly=true :core:test
```

## Updates

The app updates itself from this repo's **GitHub Releases**: Options → Advanced → **Software update**. It also checks quietly once a day at launch, and shows
"Update available" on that row. Nothing downloads or installs until you press OK.

- The first time, Android asks to allow installs from TurboCal. A toast gives the steps:
  select TurboCal, press OK to turn it on, then press Back, and press **Install** again.
- The check reads `releases/latest` without signing in, so it only works once the repository
  (or its releases) is public. Until then it says "No releases published yet."
- An update must be signed with the same key as the installed app. **A debug build can't update
  to a release build.** To switch: export the phone calendar (see above), uninstall,
  `adb install` the release APK, then re-import your feeds file and the phone calendar.

### Making a release (manual)

One-time: create a release key and keep it **outside the repo, backed up**. If it's lost,
installed phones can never update in place again.

```bash
keytool -genkeypair -v -keystore ~/keys/turbocal-release.jks -alias turbocal \
  -keyalg RSA -keysize 4096 -validity 10000
cp keystore.properties.example keystore.properties   # then fill it in (it is gitignored)
```

Each release:
1. Bump `versionCode` (+1) and `versionName` in `app/build.gradle.kts`.
2. `./gradlew test lint :app:assembleRelease`
3. `apksigner verify --print-certs app/build/outputs/apk/release/TurboCal-<version>.apk`.
   The certificate must match the previous release.
4. `adb install -r` it over the previous release. It must update in place and keep the calendars.
5. Commit, then `git tag v<version>` and `git push origin v<version>`.
6. On GitHub: *Releases* → *Draft a new release* → pick the tag → attach the APK → write
   plain-language notes (the app shows them) → **Publish**. Don't tick *pre-release*: the app
   ignores pre-releases.
7. On the phone: Options → Advanced → Software update → it should offer the new version.

## Privacy

Feed links and phone events are stored only in TurboCal's private database. They are never logged (logs show only
`https://host/…`) and never sent anywhere except to that calendar's own server. App backup is
off, so `adb backup` can't export them. The update check talks only to GitHub.
