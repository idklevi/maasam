<h1>
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/hero-dark.webp">
  <img src="docs/readme/hero-light.webp" alt="Maasam. Home is where the month is. A page for December 2026 with the 30th circled in red: the evening I wanted a better calendar widget." width="100%">
</picture>
</h1>

My phone had a calendar widget. I wanted a better one: the look of the iOS widgets, but with my events written in the days, the way Google's does it. So on 30 December 2026 I made Maasam. It's Malayalam for "month".

It now has eight widgets for Android. They read the calendars already on your phone, and they never go online.

**[Get the app](https://github.com/idklevi/maasam/releases/latest)** (Android 12 or later, 3.4 MB)

## What you're looking at

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/marks-dark.webp">
  <img src="docs/readme/marks-light.webp" alt="The Month widget with notes in red pen. The plus button makes a new event. Birthdays drop the word birthday, because the cake says it. +2 means two more events that don't fit: pull the widget taller and they do. An outlined event is an invitation you haven't answered." width="100%">
</picture>

Blue is an event, green a birthday, teal a holiday. If you gave an event its own color, it keeps it. If you declined something, it's gone.

Tap a day or an event and it opens in Google Calendar, or in your default calendar app if you don't have Google's. The arrows turn the month, and tapping the month's name takes you back to today.

## See it move

<table>
<tr>
<td width="50%"><img src="docs/readme/add.webp" alt="Recording: allowing the calendar and adding the Month widget from the gallery" width="100%"></td>
<td width="50%"><img src="docs/readme/resize.webp" alt="Recording: dragging the Month widget taller until +2 becomes two named events" width="100%"></td>
</tr>
<tr>
<td valign="top"><b>Adding one.</b> The gallery previews every widget with your own events, so you know what you're getting.</td>
<td valign="top"><b>Making it bigger.</b> Watch the 13th. The +2 turns into Lunch and Evening.</td>
</tr>
<tr>
<td width="50%"><img src="docs/readme/live.webp" alt="Recording: an event called Beach day appears on the widget by itself" width="100%"></td>
<td width="50%"><img src="docs/readme/tour.webp" alt="Recording: swiping through Home screen pages that hold all eight widgets in dark mode" width="100%"></td>
</tr>
<tr>
<td valign="top"><b>Leaving it alone.</b> Watch the 30th. A new event turns up without opening anything.</td>
<td valign="top"><b>Having all eight.</b> Nobody needs all eight. Here they are anyway, in dark mode.</td>
</tr>
</table>

## Pick one

| | Size | |
|:--|:--|:--|
| **Month** | 4×4 | The one I wanted in the first place. |
| **Month + Up Next** | 4×5 | The month, then your next events in full. |
| **Today** | 4×4 | A big date, a small month and what's next. |
| **Day** | 4×4 | Today by the hour, with a red line for now. |
| **List** | 4×3 | Coming events, day by day. |
| **Up Next Wide** | 4×2 | Today on the left, the days ahead on the right. |
| **Up Next** | 2×2 | What's left today. Fits beside a to-do widget. |
| **Mini Month** | 2×2 | Only dates, for when someone asks what day the 23rd is. |

They all resize, and they all follow dark mode.

## How that evening went

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/evening-dark.webp">
  <img src="docs/readme/evening-light.webp" alt="The evening of Wednesday 30 December, drawn like the Day widget. 7:27 PM, four sketches of an iOS-style month. 7:38, it runs. 7:40, it's Almanac. 7:41, no, it's Maasam. 7:49, a first icon. 7:58, version 1.4, and the icon is now the Malayalam letter ma. Until 8:19, seven more widgets and a gallery. 8:20, version 2.0." width="100%">
</picture>

In the commit history, the app is called Almanac for 46 seconds.

## Is it reading my calendar?

Yes, on your phone, to draw the widgets. That's the only permission it has. Maasam has no internet access, so it can't send your events anywhere, and there are no ads, analytics or accounts. The [privacy policy](PRIVACY.md) is short.

## Install

1. On your phone, download the APK from the [latest release](https://github.com/idklevi/maasam/releases/latest) and open it. Android will ask you to allow installs from your browser.
2. Open Maasam and tap **Allow calendar**.
3. Tap **Add** under a widget. To resize it, touch and hold it on the Home screen.

If you have 1.4 or older, remove it first. Maasam 2 has a new app ID, so Android installs it next to the old one.

## What it doesn't do

- Weeks always start on Monday, and the app is in English only.
- Widgets refresh when the calendar changes, when an event starts or ends, and at midnight. Android may delay each of these by several minutes.
- The red line in Day moves about every half hour.
- Android widgets can't scroll a picture, so List shows as many events as fit.

## If you want to build it

You need JDK 17 and the Android SDK with platform 36. Set `ANDROID_HOME`, or put `sdk.dir=/path/to/sdk` in `local.properties`.

```bash
./gradlew assembleRelease
```

The APK is written to `app/build/outputs/apk/release/app-release.apk`. By default it is signed with your local debug key, which is fine for your own phone. Android only installs an update over an existing copy if both were signed with the same key.

For the Play Store, create an upload key, describe it in `keystore.properties` (see [`app/build.gradle`](app/build.gradle)) and run `./gradlew bundleRelease`.

## If you want to read it

The app is plain Java with no library dependencies, in [`app/src/main/java/io/github/idklevi/maasam`](app/src/main/java/io/github/idklevi/maasam).

| File | What it does |
|:--|:--|
| `Style.java` | Lists the widgets with their names and sizes |
| `StylePainter.java` | Draws each widget and marks where taps go |
| `MonthPainter.java` | Colors, type, and the month grid with event names |
| `Widgets.java` | Updates the widgets, schedules refreshes and handles taps |
| `Event.java` | Reads events from the phone's calendar |
| `CalendarWatch.java` | Redraws the widgets when the calendar changes |
| `MainActivity.java` | The gallery: previews, calendar access and Add buttons |

Each widget is drawn as a picture, because Android doesn't load custom fonts in widget text. Invisible views on top handle taps and screen readers. After changing how a widget looks, run `tools/previews.sh` to repaint the images in the widget picker.

## Say hello

If something looks off on your phone, [open an issue](https://github.com/idklevi/maasam/issues) with a screenshot. Hide your events first.

Made by [idklevi](https://github.com/idklevi). The type is [Inter](https://github.com/rsms/inter), under the [SIL Open Font License 1.1](licenses/Inter-OFL.txt). The code doesn't have a license yet, so please ask before reusing it.

<sub>The pictures and recordings show Maasam 2.0 on an Android 16 emulator, with made-up events. Maasam is not affiliated with Apple or Google.</sub>
