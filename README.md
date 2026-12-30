# Maasam

Maasam ("month" in Malayalam) is an Android home screen widget that shows the whole month with your events in each day, styled after the iOS calendar widgets.

- Follows the phone's light or dark mode.
- Shows events from every calendar that is synced to the phone and switched on. Declined events are hidden.
- Events are blue, birthdays green and holidays teal. An event with its own color keeps it, and an outline marks an invitation you haven't answered.
- Tapping a day opens it in Google Calendar, or in your default calendar app if Google's isn't installed. The + button starts a new event.
- The arrows change the month. Tapping the month name goes back to today.

The only permission it asks for is `READ_CALENDAR`. It has no internet access.

## Install

You need Android 12 or later.

1. Download the APK from the [latest release](https://github.com/idklevi/maasam/releases/latest) on your phone and open it. Android will ask you to allow installs from your browser.
2. Open Maasam and tap **Allow calendar**.
3. Tap **Add to Home screen**, then touch and hold the widget to resize it.

## Build

You need JDK 17 and the Android SDK with platform 36. Set `ANDROID_HOME`, or put `sdk.dir=/path/to/sdk` in `local.properties`.

```bash
./gradlew assembleRelease
```

The APK is written to `app/build/outputs/apk/release/app-release.apk`. It is signed with your local debug key, which is fine for your own phone but not for the Play Store. Android only installs an update over an existing copy if both were signed with the same key.

## Code

Everything is in `app/src/main/java/dev/monthwidget`, in plain Java with no library dependencies.

| File | What it does |
|---|---|
| `MonthWidget.java` | Builds the widget and handles taps, theme and the midnight update |
| `MonthPainter.java` | Draws the title and the month grid, and shortens event names |
| `Event.java` | Reads events from the phone's calendar |
| `CalendarWatch.java` | Redraws the widget when the calendar changes |
| `MainActivity.java` | Asks for calendar access and adds the widget |

The month is drawn as a picture because Android doesn't load custom fonts in widget text. Invisible day cells on top handle taps and screen readers.

## Known limits

- Weeks always start on Monday.
- The date marker can move up to an hour after midnight, because the app uses an inexact alarm.
- Long names are cut to the words that fit, and a crowded day ends in a count such as "+2".

## Font

Maasam includes [Inter](https://github.com/rsms/inter), licensed under the [SIL Open Font License 1.1](licenses/Inter-OFL.txt).
