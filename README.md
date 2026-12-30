# Maasam

Maasam ("month" in Malayalam) is an Android app with eight calendar widgets in the style of the iOS ones. They show the events from the calendars on your phone, Google Calendar's included.

| Widget | Size | What it shows |
|---|---|---|
| Month | 4×4 | Every day with its events |
| Month + Up Next | 4×5 | The full month over your next events |
| Today | 4×4 | The date, a small month and what's next |
| Up Next | 2×2 | Today and what follows |
| Up Next Wide | 4×2 | Today beside the days ahead |
| Mini Month | 2×2 | The month at a glance |
| List | 4×3 | Your coming events, day by day |
| Day | 4×4 | Today, hour by hour |

<p>
<img src="app/src/main/res/drawable-night-nodpi/preview_month.png" width="270" alt="Month widget">
<img src="app/src/main/res/drawable-night-nodpi/preview_today.png" width="270" alt="Today widget">
<img src="app/src/main/res/drawable-nodpi/preview_day.png" width="270" alt="Day widget">
</p>

- Every widget can be resized and follows the phone's light or dark mode.
- Events are blue, birthdays green and holidays teal. An event with its own color keeps it. In the month views, an outline marks an invitation you haven't answered. Declined events are hidden.
- Tapping an event or a day opens it in Google Calendar, or in your default calendar app if Google's isn't installed. The + button starts a new event.

The only permission it asks for is `READ_CALENDAR`. It has no internet access. See the [privacy policy](PRIVACY.md).

## Install

You need Android 12 or later.

1. Download the APK from the [latest release](https://github.com/idklevi/maasam/releases/latest) on your phone and open it. Android will ask you to allow installs from your browser.
2. Open Maasam and tap **Allow calendar**.
3. Tap **Add** under a widget, then touch and hold it on the Home screen to resize it.

Versions up to 1.4 used a different app ID, so Maasam 2 installs next to them. Remove the old one.

## Build

You need JDK 17 and the Android SDK with platform 36. Set `ANDROID_HOME`, or put `sdk.dir=/path/to/sdk` in `local.properties`.

```bash
./gradlew assembleRelease
```

The APK is written to `app/build/outputs/apk/release/app-release.apk`. By default it is signed with your local debug key, which is fine for your own phone. Android only installs an update over an existing copy if both were signed with the same key.

For the Play Store, create an upload key, describe it in `keystore.properties` (see `app/build.gradle`) and run `./gradlew bundleRelease`.

## Code

The app is in `app/src/main/java/io/github/idklevi/maasam`, in plain Java with no library dependencies.

| File | What it does |
|---|---|
| `Style.java` | Lists the widgets with their names and sizes |
| `StylePainter.java` | Draws each widget and marks where taps go |
| `MonthPainter.java` | Colors, type, and the month grid with event names |
| `Widgets.java` | Updates the widgets, schedules refreshes and handles taps |
| `Event.java` | Reads events from the phone's calendar |
| `CalendarWatch.java` | Redraws the widgets when the calendar changes |
| `MainActivity.java` | The gallery: previews, calendar access and Add buttons |

Each widget is drawn as a picture because Android doesn't load custom fonts in widget text. Invisible views on top handle taps and screen readers. After changing how a widget looks, run `tools/previews.sh` to repaint the images in the widget picker.

## Known limits

- Weeks always start on Monday, and the app is in English only.
- Widgets refresh when the calendar changes, when an event starts or ends, and at midnight. Android may delay each of these by several minutes. The red line in Day moves about every half hour.
- Android widgets can't scroll a picture, so List shows as many events as fit.

## Font

Maasam includes [Inter](https://github.com/rsms/inter), licensed under the [SIL Open Font License 1.1](licenses/Inter-OFL.txt).
