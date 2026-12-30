package dev.monthwidget;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract.Attendees;
import android.provider.CalendarContract.Instances;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.JulianFields;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** One event as the month shows it: the days it covers, and how it looks. */
final class Event {
    static final int NORMAL = 0, BIRTHDAY = 1, HOLIDAY = 2;
    private static final Pattern BIRTHDAY_SUFFIX = Pattern.compile("['\u2019]s?\\s+birthday$", Pattern.CASE_INSENSITIVE);

    String title;
    LocalDate first, last;
    boolean allDay, invited;
    int kind;
    int customColor; // 0 unless this one event was given its own color
    long begin;

    int days() { return (int) (last.toEpochDay() - first.toEpochDay()) + 1; }

    static List<Event> load(Context context, LocalDate from, LocalDate to) {
        ZoneId zone = ZoneId.systemDefault();
        Uri.Builder uri = Instances.CONTENT_URI.buildUpon();
        // A day of slack each side: all-day events are stored in UTC.
        ContentUris.appendId(uri, from.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli());
        ContentUris.appendId(uri, to.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli());
        String[] columns = {Instances.TITLE, Instances.START_DAY, Instances.END_DAY, Instances.END_MINUTE, Instances.ALL_DAY,
                Instances.BEGIN, Instances.END, Instances.SELF_ATTENDEE_STATUS, Instances.EVENT_COLOR, Instances.OWNER_ACCOUNT};
        List<Event> events = new ArrayList<>();
        try (Cursor c = context.getContentResolver().query(uri.build(), columns, Instances.VISIBLE + "=1", null, null)) {
            while (c != null && c.moveToNext()) {
                int status = c.getInt(7);
                if (status == Attendees.ATTENDEE_STATUS_DECLINED) continue;
                Event e = new Event();
                e.title = c.isNull(0) || c.getString(0).isBlank() ? "(No title)" : c.getString(0).trim();
                e.first = LocalDate.MIN.with(JulianFields.JULIAN_DAY, c.getInt(1));
                e.last = LocalDate.MIN.with(JulianFields.JULIAN_DAY, c.getInt(2));
                e.allDay = c.getInt(4) == 1;
                e.begin = c.getLong(5);
                long length = c.getLong(6) - e.begin;
                // An overnight event belongs to the evening it starts, as in Google Calendar.
                if (!e.allDay && length < 86_400_000L) e.last = e.first;
                else if (!e.allDay && c.getInt(3) == 0 && e.last.isAfter(e.first)) e.last = e.last.minusDays(1);
                e.invited = status == Attendees.ATTENDEE_STATUS_INVITED;
                e.customColor = c.isNull(8) ? 0 : c.getInt(8);
                String owner = c.isNull(9) ? "" : c.getString(9);
                boolean suffix = BIRTHDAY_SUFFIX.matcher(e.title).find();
                e.kind = owner.contains("holiday@") ? HOLIDAY : suffix || owner.contains("#contacts@") ? BIRTHDAY : NORMAL;
                if (suffix) e.title = BIRTHDAY_SUFFIX.matcher(e.title).replaceFirst("");
                if (!e.last.isBefore(from) && !e.first.isAfter(to)) events.add(e);
            }
        }
        // Long bars first so that they hold the top lane, then all-day, then by time.
        events.sort((a, b) -> {
            int r = a.first.compareTo(b.first);
            if (r == 0) r = Integer.compare(b.days(), a.days());
            if (r == 0) r = Boolean.compare(b.allDay, a.allDay);
            if (r == 0) r = a.allDay ? Integer.compare(a.kind, b.kind) : Long.compare(a.begin, b.begin);
            return r != 0 ? r : a.title.compareToIgnoreCase(b.title);
        });
        return events;
    }
}
