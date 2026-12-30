package io.github.idklevi.maasam;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Events;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** What all widgets share. Android wants one class for each entry in the widget picker: they are at the end. */
public abstract class Widgets extends AppWidgetProvider {
    private static final String STEP = "io.github.idklevi.maasam.STEP", TODAY = "io.github.idklevi.maasam.TODAY";
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();

    @Override public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
        if (AppWidgetManager.ACTION_APPWIDGET_DELETED.equals(action)) prefs(context).edit().remove("month" + id).remove("day" + id).apply();
        if (STEP.equals(action)) show(context, id, shown(context, id).plusMonths(intent.getIntExtra("by", 0)));
        if (TODAY.equals(action)) show(context, id, YearMonth.now());
        work(goAsync(), () -> {
            update(context, Style.of(getClass()));
            schedule(context);
        });
    }

    private static void work(PendingResult result, Runnable job) {
        WORK.execute(() -> {
            try {
                job.run();
            } finally {
                result.finish();
            }
        });
    }

    static void updateAll(Context context) {
        for (Style style : Style.values()) update(context, style);
        schedule(context);
    }

    private static int[] ids(Context context, Style style) {
        return AppWidgetManager.getInstance(context).getAppWidgetIds(new ComponentName(context, style.provider));
    }

    private static void update(Context context, Style style) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        for (int id : ids(context, style)) {
            try {
                manager.updateAppWidget(id, build(context, manager, style, id));
            } catch (RuntimeException e) {
                Log.e("Maasam", "Could not update " + style + " " + id, e);
            }
        }
    }

    /** Wakes the widgets when the calendar changes, at midnight, and when an event of today starts or ends. */
    private static void schedule(Context context) {
        boolean any = false;
        for (Style style : Style.values()) any |= ids(context, style).length > 0;
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        PendingIntent refresh = PendingIntent.getBroadcast(context, 0, new Intent(context, Refresh.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (!any) {
            alarms.cancel(refresh);
            CalendarWatch.stop(context);
            return;
        }
        LocalDate today = LocalDate.now();
        long now = System.currentTimeMillis(), next = today.plusDays(1).atTime(LocalTime.of(0, 0, 5)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        if (allowed(context)) {
            CalendarWatch.start(context);
            for (Event e : Event.upcoming(context, today, now)) {
                if (e.allDay) continue;
                if (e.begin > now) next = Math.min(next, e.begin + 1000);
                if (e.end > now) next = Math.min(next, e.end + 1000);
            }
        }
        // 10 minutes is the tightest window that needs no exact-alarm permission.
        alarms.setWindow(AlarmManager.RTC_WAKEUP, next, 600_000, refresh);
    }

    private static RemoteViews build(Context context, AppWidgetManager manager, Style style, int id) {
        Bundle options = manager.getAppWidgetOptions(id);
        // Portrait size: the launcher reports it as the least width and the most height.
        float width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        if (width < 60 || height < 60) { width = style.width; height = style.height; }
        width = Math.min(width, 900);
        height = Math.min(height, 1000);

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);
        views.removeAllViews(R.id.hits);
        boolean allowed = allowed(context);
        views.setViewVisibility(R.id.notice, allowed ? View.GONE : View.VISIBLE);
        views.setViewVisibility(R.id.picture, allowed ? View.VISIBLE : View.INVISIBLE);
        if (!allowed) {
            views.setOnClickPendingIntent(R.id.notice, activity(context, new Intent(context, MainActivity.class), 0));
            return views;
        }

        StylePainter.Data data = new StylePainter.Data();
        data.month = shown(context, id);
        data.today = LocalDate.now();
        data.now = System.currentTimeMillis();
        LocalDate start = MonthPainter.gridStart(data.month);
        data.inMonth = Event.load(context, start, start.plusDays(MonthPainter.weeks(data.month) * 7L - 1));
        data.upcoming = Event.upcoming(context, data.today, data.now);

        // Both looks go along, and the launcher picks one, so dark mode switches at once.
        // Android allows 1.5 screens of pixels for a widget: each look gets at most 0.7.
        DisplayMetrics screen = context.getResources().getDisplayMetrics();
        float scale = (float) Math.min(screen.density, Math.sqrt(0.7 * screen.widthPixels * screen.heightPixels / (width * height)));
        StylePainter painter = new StylePainter(context, false);
        Bitmap light = painter.paint(style, width, height, scale, false, data), dark = new StylePainter(context, true).paint(style, width, height, scale, false, data);
        views.setIcon(R.id.picture, "setImageIcon", Icon.createWithBitmap(light), Icon.createWithBitmap(dark));
        for (StylePainter.Hit hit : painter.hits) views.addView(R.id.hits, hit(context, style, id, hit, painter, data));
        return views;
    }

    /** An invisible view over a part of the picture, for taps and for screen readers. */
    private static RemoteViews hit(Context context, Style style, int id, StylePainter.Hit hit, StylePainter painter, StylePainter.Data data) {
        RemoteViews view = new RemoteViews(context.getPackageName(), R.layout.hit);
        int dp = TypedValue.COMPLEX_UNIT_DIP;
        view.setViewLayoutMargin(R.id.hit, RemoteViews.MARGIN_LEFT, hit.area.left, dp);
        view.setViewLayoutMargin(R.id.hit, RemoteViews.MARGIN_TOP, hit.area.top, dp);
        view.setViewLayoutWidth(R.id.hit, hit.area.width(), dp);
        view.setViewLayoutHeight(R.id.hit, hit.area.height(), dp);
        String words = "";
        PendingIntent tap = null;
        switch (hit.target) {
            case PREVIOUS -> { words = "Previous month"; tap = broadcast(context, style, STEP, id, -1); }
            case NEXT -> { words = "Next month"; tap = broadcast(context, style, STEP, id, 1); }
            case THIS_MONTH -> {
                words = data.month.format(DateTimeFormatter.ofPattern("LLLL yyyy")) + ", go to today";
                tap = broadcast(context, style, TODAY, id, 0);
            }
            case ADD -> { words = "Add event"; tap = activity(context, calendar(context, new Intent(Intent.ACTION_INSERT, Events.CONTENT_URI)), 0); }
            case EVENT -> {
                Event e = hit.event;
                words = describe(e) + ", " + e.day(data.today).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)) + ", " + painter.time(e);
                Intent open = new Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(Events.CONTENT_URI, e.id))
                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end);
                // Repeats of an event share its address, so the start time tells them apart.
                tap = activity(context, calendar(context, open), Long.hashCode(e.begin));
            }
            case DAY -> {
                StringBuilder all = new StringBuilder(hit.day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)));
                for (Event e : data.inMonth) if (!hit.day.isBefore(e.first) && !hit.day.isAfter(e.last)) all.append(", ").append(describe(e));
                words = all.toString();
                long noon = hit.day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                Uri uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(String.valueOf(noon)).build();
                tap = activity(context, calendar(context, new Intent(Intent.ACTION_VIEW, uri)), 0);
            }
        }
        view.setContentDescription(R.id.hit, words);
        view.setOnClickPendingIntent(R.id.hit, tap);
        return view;
    }

    private static String describe(Event e) { return e.fullTitle + (e.invited ? ", not answered" : ""); }

    /** The month that a widget was turned to. It goes back to the current one the next day. */
    private static YearMonth shown(Context context, int id) {
        SharedPreferences prefs = prefs(context);
        if (prefs.getLong("day" + id, 0) != LocalDate.now().toEpochDay()) return YearMonth.now();
        return YearMonth.parse(prefs.getString("month" + id, YearMonth.now().toString()));
    }

    private static void show(Context context, int id, YearMonth month) {
        prefs(context).edit().putString("month" + id, month.toString()).putLong("day" + id, LocalDate.now().toEpochDay()).apply();
    }

    private static SharedPreferences prefs(Context context) { return context.getSharedPreferences("shown", Context.MODE_PRIVATE); }

    static boolean allowed(Context context) {
        return context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    /** Google Calendar where it is installed, else whichever calendar app the phone has. */
    private static Intent calendar(Context context, Intent intent) {
        Intent google = new Intent(intent).setPackage("com.google.android.calendar");
        return context.getPackageManager().resolveActivity(google, 0) != null ? google : intent;
    }

    private static PendingIntent activity(Context context, Intent intent, int code) {
        return PendingIntent.getActivity(context, code, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static PendingIntent broadcast(Context context, Style style, String action, int id, int by) {
        Intent intent = new Intent(context, style.provider).setAction(action).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra("by", by);
        return PendingIntent.getBroadcast(context, id * 3 + by + 1, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** The clock moved on, or the time zone, the language or the app changed. */
    public static class Refresh extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) { work(goAsync(), () -> updateAll(context)); }
    }

    public static class Month extends Widgets {}
    public static class MonthNext extends Widgets {}
    public static class Today extends Widgets {}
    public static class UpNext extends Widgets {}
    public static class UpNextWide extends Widgets {}
    public static class MiniMonth extends Widgets {}
    public static class Agenda extends Widgets {}
    public static class Day extends Widgets {}
}
