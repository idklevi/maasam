package dev.monthwidget;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Events;
import android.util.Log;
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

public class MonthWidget extends AppWidgetProvider {
    private static final String STEP = "dev.monthwidget.STEP", TODAY = "dev.monthwidget.TODAY", MIDNIGHT = "dev.monthwidget.MIDNIGHT";
    private static final int[] DAYS = {R.id.d0, R.id.d1, R.id.d2, R.id.d3, R.id.d4, R.id.d5, R.id.d6};
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();

    @Override public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
        if (AppWidgetManager.ACTION_APPWIDGET_DELETED.equals(action)) {
            prefs(context).edit().remove("month" + id).remove("day" + id).apply();
            return;
        }
        if (AppWidgetManager.ACTION_APPWIDGET_DISABLED.equals(action)) {
            CalendarWatch.stop(context);
            context.getSystemService(AlarmManager.class).cancel(broadcast(context, MIDNIGHT, 0, 0));
            return;
        }
        if (STEP.equals(action)) show(context, id, shown(context, id).plusMonths(intent.getIntExtra("by", 0)));
        if (TODAY.equals(action)) show(context, id, YearMonth.now());
        PendingResult result = goAsync();
        WORK.execute(() -> {
            try {
                updateAll(context);
            } finally {
                result.finish();
            }
        });
    }

    static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, MonthWidget.class));
        if (ids.length == 0) return;
        for (int id : ids) {
            try {
                manager.updateAppWidget(id, build(context, manager, id));
            } catch (RuntimeException e) {
                Log.e("MonthWidget", "Could not update widget " + id, e);
            }
        }
        if (allowed(context)) CalendarWatch.start(context);
        // Moves the red circle on. Inexact, so it needs no alarm permission.
        long midnight = LocalDate.now().plusDays(1).atTime(LocalTime.of(0, 0, 5)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        context.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, midnight, broadcast(context, MIDNIGHT, 0, 0));
    }

    private static RemoteViews build(Context context, AppWidgetManager manager, int id) {
        Bundle options = manager.getAppWidgetOptions(id);
        // Portrait size: the launcher reports it as the least width and the most height.
        float width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        if (width < 100 || height < 100) { width = 370; height = 374; }
        float gridWidth = Math.min(width, 900) - 22, gridHeight = Math.min(height, 1000) - 61;

        YearMonth month = shown(context, id);
        LocalDate today = LocalDate.now(), start = MonthPainter.gridStart(month);
        int weeks = MonthPainter.weeks(month);
        boolean allowed = allowed(context);
        MonthPainter light = new MonthPainter(context, false), dark = new MonthPainter(context, true);

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);
        // Both looks go along, and the launcher picks one, so dark mode switches at once.
        views.setIcon(R.id.title, "setImageIcon", Icon.createWithBitmap(light.title(month, gridWidth - 114)), Icon.createWithBitmap(dark.title(month, gridWidth - 114)));
        views.setContentDescription(R.id.title, month.format(DateTimeFormatter.ofPattern("LLLL yyyy")) + ", go to today");
        views.setOnClickPendingIntent(R.id.title, broadcast(context, TODAY, id, 0));
        views.setOnClickPendingIntent(R.id.prev, broadcast(context, STEP, id, -1));
        views.setOnClickPendingIntent(R.id.next, broadcast(context, STEP, id, 1));
        views.setOnClickPendingIntent(R.id.add, activity(context, calendar(context, new Intent(Intent.ACTION_INSERT, Events.CONTENT_URI))));
        views.removeAllViews(R.id.taps);
        views.setViewVisibility(R.id.notice, allowed ? View.GONE : View.VISIBLE);
        views.setViewVisibility(R.id.grid, allowed ? View.VISIBLE : View.INVISIBLE);
        if (!allowed) {
            views.setOnClickPendingIntent(R.id.notice, activity(context, new Intent(context, MainActivity.class)));
            return views;
        }

        List<Event> events = Event.load(context, start, start.plusDays(weeks * 7L - 1));
        views.setIcon(R.id.grid, "setImageIcon", Icon.createWithBitmap(light.grid(month, today, events, gridWidth, gridHeight)),
                Icon.createWithBitmap(dark.grid(month, today, events, gridWidth, gridHeight)));
        DateTimeFormatter spoken = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL);
        for (int w = 0; w < weeks; w++) {
            RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.week);
            for (int i = 0; i < 7; i++) {
                LocalDate day = start.plusDays(w * 7L + i);
                StringBuilder words = new StringBuilder(day.format(spoken));
                for (Event e : events) {
                    if (day.isBefore(e.first) || day.isAfter(e.last)) continue;
                    words.append(", ").append(e.title).append(e.kind == Event.BIRTHDAY ? ", birthday" : e.invited ? ", not answered" : "");
                }
                long noon = day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                Uri uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(String.valueOf(noon)).build();
                row.setContentDescription(DAYS[i], words);
                row.setOnClickPendingIntent(DAYS[i], activity(context, calendar(context, new Intent(Intent.ACTION_VIEW, uri))));
            }
            views.addView(R.id.taps, row);
        }
        return views;
    }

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

    private static PendingIntent activity(Context context, Intent intent) {
        return PendingIntent.getActivity(context, 0, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static PendingIntent broadcast(Context context, String action, int id, int by) {
        Intent intent = new Intent(context, MonthWidget.class).setAction(action).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra("by", by);
        return PendingIntent.getBroadcast(context, id * 3 + by + 1, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
