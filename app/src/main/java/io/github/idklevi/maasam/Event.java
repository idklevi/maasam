package io.github.idklevi.maasam;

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

    long id;
    String title; // short: a birthday is only the name
    String fullTitle;
    LocalDate first, last;
    boolean allDay, invited;
    int kind;
    int customColor; // 0 unless this one event was given its own color
    long begin, end;

    int days() { return (int) (last.toEpochDay() - first.toEpochDay()) + 1; }

    static List<Event> load(Context context, LocalDate from, LocalDate to) {
        ZoneId zone = ZoneId.systemDefault();
        Uri.Builder uri = Instances.CONTENT_URI.buildUpon();
        // A day of slack each side: all-day events are stored in UTC.
        ContentUris.appendId(uri, from.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli());
        ContentUris.appendId(uri, to.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli());
        String[] columns = {Instances.TITLE, Instances.START_DAY, Instances.END_DAY, Instances.END_MINUTE, Instances.ALL_DAY,
                Instances.BEGIN, Instances.END, Instances.SELF_ATTENDEE_STATUS, Instances.EVENT_COLOR, Instances.OWNER_ACCOUNT, Instances.EVENT_ID};
        List<Event> events = new ArrayList<>();
        try (Cursor c = context.getContentResolver().query(uri.build(), columns, Instances.VISIBLE + "=1", null, null)) {
            while (c != null && c.moveToNext()) {
                int status = c.getInt(7);
                if (status == Attendees.ATTENDEE_STATUS_DECLINED) continue;
                Event e = new Event();
                e.title = c.isNull(0) || c.getString(0).isBlank() ? "(No title)" : c.getString(0).trim();
                e.fullTitle = e.title;
                e.id = c.getLong(10);
                e.first = LocalDate.MIN.with(JulianFields.JULIAN_DAY, c.getInt(1));
                e.last = LocalDate.MIN.with(JulianFields.JULIAN_DAY, c.getInt(2));
                e.allDay = c.getInt(4) == 1;
                e.begin = c.getLong(5);
                e.end = c.getLong(6);
                long length = e.end - e.begin;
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
        sort(events);
        return events;
    }

    private static void sort(List<Event> events) {
        // Long bars first so that they hold the top lane, then all-day, then by time.
        events.sort((a, b) -> {
            int r = a.first.compareTo(b.first);
            if (r == 0) r = Integer.compare(b.days(), a.days());
            if (r == 0) r = Boolean.compare(b.allDay, a.allDay);
            if (r == 0) r = a.allDay ? Integer.compare(a.kind, b.kind) : Long.compare(a.begin, b.begin);
            return r != 0 ? r : a.title.compareToIgnoreCase(b.title);
        });
    }

    /** What is still to come, soonest first. An event that is on now counts. */
    static List<Event> upcoming(Context context, LocalDate today, long now) { return remaining(load(context, today, today.plusDays(60)), today, now); }

    private static List<Event> remaining(List<Event> all, LocalDate today, long now) {
        List<Event> left = new ArrayList<>();
        for (Event e : all) if (e.allDay ? !e.last.isBefore(today) : e.end > now) left.add(e);
        left.sort((a, b) -> {
            int r = a.day(today).compareTo(b.day(today));
            if (r == 0) r = Boolean.compare(b.allDay, a.allDay);
            return r != 0 ? r : Long.compare(a.begin, b.begin);
        });
        return left;
    }

    /** The day to list it under: today for one that began earlier. */
    LocalDate day(LocalDate today) { return first.isBefore(today) ? today : first; }

    /** Made-up events for the gallery and the widget picker, around the given day. */
    static List<Event> sample(LocalDate today) {
        List<Event> all = new ArrayList<>();
        LocalDate m = today.withDayOfMonth(1);
        all.add(make("Design review", today, 10, 0, 60, NORMAL));
        all.add(make("Lunch with Anu", today, 13, 0, 60, NORMAL));
        all.add(make("Evening run", today, 18, 30, 45, NORMAL));
        all.add(make("Meera's birthday", today.plusDays(1), -1, 0, 0, BIRTHDAY));
        all.add(make("Dentist", today.plusDays(1), 16, 0, 30, NORMAL));
        all.add(make("Team call", today.plusDays(2), 11, 0, 30, NORMAL));
        all.add(make("Project deadline", today.plusDays(4), -1, 0, 0, NORMAL));
        all.add(make("Movie night", today.plusDays(5), 20, 0, 150, NORMAL));
        int[] days = {1, 4, 9, 20, 26};
        String[] titles = {"Rent due", "Arjun's birthday", "Maths exam", "Book club", "Public holiday"};
        int[] kinds = {NORMAL, BIRTHDAY, NORMAL, NORMAL, HOLIDAY};
        for (int i = 0; i < days.length; i++) {
            LocalDate d = m.plusDays(days[i]);
            if (d.isBefore(today) || d.isAfter(today.plusDays(5))) all.add(make(titles[i], d, -1, 0, 0, kinds[i]));
        }
        LocalDate trip = m.plusDays(5).with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.FRIDAY));
        if (trip.plusDays(2).isBefore(today) || trip.isAfter(today.plusDays(5))) {
            Event e = make("Weekend trip", trip, -1, 0, 0, NORMAL);
            e.last = trip.plusDays(2);
            all.add(e);
        }
        sort(all);
        return all;
    }

    static List<Event> sampleUpcoming(LocalDate today, long now) { return remaining(sample(today), today, now); }

    private static Event make(String title, LocalDate day, int hour, int minute, int length, int kind) {
        Event e = new Event();
        e.fullTitle = title;
        e.title = BIRTHDAY_SUFFIX.matcher(title).replaceFirst("");
        e.first = e.last = day;
        e.kind = kind;
        e.allDay = hour < 0;
        e.begin = day.atTime(Math.max(0, hour), minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        e.end = e.begin + (e.allDay ? 86_400_000L : length * 60_000L);
        return e;
    }
}
