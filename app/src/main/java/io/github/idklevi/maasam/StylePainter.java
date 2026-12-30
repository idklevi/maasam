package io.github.idklevi.maasam;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Paints each widget style, and notes where a tap does something. */
final class StylePainter extends MonthPainter {
    /** What a widget shows. */
    static final class Data {
        YearMonth month;
        LocalDate today;
        long now;
        List<Event> inMonth, upcoming;
    }

    enum Target { DAY, EVENT, ADD, PREVIOUS, NEXT, THIS_MONTH }

    static final class Hit {
        final RectF area;
        final Target target;
        final LocalDate day;
        final Event event;

        Hit(RectF area, Target target, LocalDate day, Event event) {
            this.area = area;
            this.target = target;
            this.day = day;
            this.event = event;
        }
    }

    static final int GROUND_LIGHT = 0xFFFFFFFF, GROUND_DARK = 0xFF1C1C1E;
    static final float CORNER = 26;
    private static final float ROW = 46, GAP = 6;

    private final Context context;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Canvas c;
    private Data data;
    final List<Hit> hits = new ArrayList<>();

    StylePainter(Context context, boolean dark) {
        super(context, dark);
        this.context = context;
    }

    /** @param scale pixels for each dp */
    Bitmap paint(Style style, float w, float h, float scale, boolean ground, Data data) {
        Bitmap bitmap = Bitmap.createBitmap(Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)), Bitmap.Config.ARGB_8888);
        c = new Canvas(bitmap);
        c.scale(scale, scale);
        this.data = data;
        hits.clear();
        if (ground) box(0, 0, w, h, CORNER, dark ? GROUND_DARK : GROUND_LIGHT);
        switch (style) {
            case MONTH -> month(w, h);
            case MONTH_NEXT -> monthNext(w, h);
            case TODAY -> today(w, h);
            case UP_NEXT, UP_NEXT_WIDE -> upNext(w, h);
            case MINI_MONTH -> {
                miniMonth(YearMonth.from(data.today), 14, 14, w - 28, h - 26, false);
                hits.add(new Hit(new RectF(0, 0, w, h), Target.DAY, data.today, null));
            }
            case LIST -> list(16, 16, w - 32, h - 28, data.upcoming, true);
            case DAY -> day(w, h);
        }
        return bitmap;
    }

    // ---- Month

    private void month(float w, float h) {
        float y = 9 + 22;
        title(c, data.month, 16, y, w - 27 - 114 - 6);
        hit(0, 9, w - 11 - 114, 53, Target.THIS_MONTH);
        float x = w - 11 - 114;
        button(x + 19, y, Target.PREVIOUS);
        button(x + 57, y, Target.NEXT);
        button(x + 95, y, Target.ADD);
        float gw = w - 22, gh = h - 61;
        c.save();
        c.translate(11, 53);
        grid(c, data.month, data.today, data.inMonth, gw, gh);
        c.restore();
        int weeks = weeks(data.month);
        float rowHeight = (gh - WEEKDAY_ROW) / weeks;
        for (int i = 0; i < weeks * 7; i++) {
            float left = 11 + gw / 7 * (i % 7), top = 53 + WEEKDAY_ROW + rowHeight * (i / 7);
            hits.add(new Hit(new RectF(left, top, left + gw / 7, top + rowHeight), Target.DAY, gridStart(data.month).plusDays(i), null));
        }
    }

    private void monthNext(float w, float h) {
        int rows = Math.min(h < 430 ? 1 : h < 620 ? 2 : 3, Math.max(1, data.upcoming.size()));
        float bottom = 30 + rows * (ROW + GAP) + 6;
        month(w, h - bottom + 4);
        rule(11, h - bottom, w - 22);
        label("Up next", 18, h - bottom + 20, soft);
        rows(11, h - bottom + 30, w - 22, rows);
    }

    // ---- Today: the date, a small month, what's next

    private void today(float w, float h) {
        int rows = (int) Math.max(0, Math.min(Math.max(1, data.upcoming.size()), (h - 24 - 175 - 26) / (ROW + GAP)));
        float bottom = rows == 0 ? 14 : 26 + rows * (ROW + GAP) + 8, top = h - bottom;
        float left = w * 0.38f;
        date(18, 16, left - 22, true);
        long count = data.upcoming.stream().filter(e -> e.day(data.today).equals(data.today)).count();
        TextPaint p = text(regular, 12.5f, soft);
        c.drawText(cut(count == 0 ? "No more events" : count == 1 ? "1 event left" : count + " events left", p, left - 18), 18, 104, p);
        if (top > 160) button(18 + 15, top - 22, Target.ADD);
        miniMonth(YearMonth.from(data.today), left, 16, w - left - 14, top - 20, true);
        if (rows == 0) return;
        label("Up next", 20, top + 14, soft);
        rows(14, top + 24, w - 28, rows);
    }

    // ---- Up Next, small and wide

    private void upNext(float w, float h) {
        boolean wide = w >= 250;
        float column = wide ? w * 0.42f : w;
        List<Event> now = new ArrayList<>(), later = new ArrayList<>();
        for (Event e : data.upcoming) (e.day(data.today).equals(data.today) ? now : later).add(e);
        date(16, 14, column - 24, false);
        hit(0, 0, column, 66, Target.DAY, data.today);
        float y = 70, room = h - 8;
        if (now.isEmpty()) {
            TextPaint p = text(regular, 13, soft);
            c.drawText(cut("No more events", p, column - 28), 16, y + 12, p);
            c.drawText(cut("today", p, column - 28), 16, y + 28, p);
            if (!wide && !later.isEmpty() && y + 40 + 32 <= room) line(later.get(0), 16, y + 40, column - 28, dayName(later.get(0).first));
        } else {
            for (Event e : now) {
                if (y + 32 > room) break;
                line(e, 16, y, column - 28, time(e));
                y += 39;
            }
        }
        if (!wide) return;
        fill.setColor(line);
        c.drawRect(column, 16, column + 0.7f, h - 16, fill);
        if (later.isEmpty()) {
            TextPaint p = text(regular, 13, soft);
            c.drawText(cut("Nothing planned", p, w - column - 28), column + 14, 30, p);
        } else list(column + 14, 14, w - column - 28, h - 24, later, false);
    }

    /** Weekday in red over a large day number. */
    private void date(float x, float y, float room, boolean large) {
        TextPaint day = text(bold, large ? 12.5f : 12, red);
        String name = data.today.getDayOfWeek().getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault()).toUpperCase(Locale.getDefault());
        if (day.measureText(name) > room) name = data.today.getDayOfWeek().getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault()).toUpperCase(Locale.getDefault());
        c.drawText(cut(name, day, room), x, y + 11, day);
        TextPaint number = text(regular, large ? 56 : 38, ink);
        number.setLetterSpacing(-0.03f);
        c.drawText(String.valueOf(data.today.getDayOfMonth()), x - (large ? 3 : 2), y + (large ? 62 : 46), number);
        if (large) hit(0, 0, x + room, 100, Target.DAY, data.today);
    }

    // ---- List

    /** Events under the name of their day, as many as fit whole. */
    private void list(float x, float y, float w, float h, List<Event> events, boolean todayToo) {
        float bottom = y + h;
        LocalDate last = null;
        boolean empty = events.isEmpty() || !events.get(0).day(data.today).equals(data.today);
        if (todayToo && empty) {
            y = heading(data.today, x, y, w);
            TextPaint p = text(regular, 13, soft);
            c.drawText("No more events", x, y + 13, p);
            y += 28;
            last = data.today;
        }
        for (Event e : events) {
            LocalDate day = e.day(data.today);
            boolean head = !day.equals(last);
            float need = (head ? 21 + (last == null ? 0 : 5) : 0) + 32;
            if (y + need > bottom) break;
            if (head) {
                if (last != null) y += 5;
                y = heading(day, x, y, w);
                last = day;
            }
            line(e, x, y, w, time(e));
            y += 38;
        }
    }

    private float heading(LocalDate day, float x, float y, float w) {
        long away = ChronoUnit.DAYS.between(data.today, day);
        TextPaint p = text(bold, 11.5f, away == 0 ? red : soft);
        String date = day.format(DateTimeFormatter.ofPattern("EEE d MMM"));
        String words = away == 0 ? "Today" : away == 1 ? "Tomorrow" : date;
        c.drawText(cut((away < 2 && w > 220 ? words + ", " + date : words).toUpperCase(Locale.getDefault()), p, w), x, y + 11, p);
        return y + 21;
    }

    /** A colored bar, the title, and one line under it. 32 high. */
    private void line(Event e, float x, float y, float w, String under) {
        box(x, y, x + 3.5f, y + 32, 1.75f, color(e));
        TextPaint p = text(semibold, 13.5f, ink);
        p.setLetterSpacing(-0.01f);
        c.drawText(cut(e.fullTitle, p, w - 10), x + 10, y + 12.5f, p);
        TextPaint s = text(regular, 12, soft);
        if (s.measureText(under) > w - 10) under = under.split(" \u2013 ")[0]; // no room for the end time
        c.drawText(cut(under, s, w - 10), x + 10, y + 28, s);
        hits.add(new Hit(new RectF(x - 4, y - 3, x + w + 4, y + 35), Target.EVENT, null, e));
    }

    /** Tinted cards for the next events. */
    private void rows(float x, float y, float w, int count) {
        if (data.upcoming.isEmpty()) {
            box(x, y, x + w, y + ROW, 12, line);
            TextPaint p = text(regular, 13.5f, soft);
            c.drawText("Nothing planned", x + 14, y + ROW / 2 + 5, p);
            return;
        }
        for (Event e : data.upcoming.subList(0, count)) {
            box(x, y, x + w, y + ROW, 12, tint(e));
            box(x + 9, y + 8, x + 12.5f, y + ROW - 8, 1.75f, color(e));
            long days = ChronoUnit.DAYS.between(data.today, e.day(data.today));
            String when = days > 1 ? "in " + days + " days" : days == 1 ? "Tomorrow" : e.begin <= data.now && !e.allDay ? "Now" : "Today";
            TextPaint side = text(semibold, 12, textColor(e));
            side.setTextAlign(Paint.Align.RIGHT);
            c.drawText(when, x + w - 12, y + ROW / 2 + 4.5f, side);
            float room = w - 34 - side.measureText(when) - 10;
            TextPaint p = text(semibold, 14, ink);
            p.setLetterSpacing(-0.01f);
            c.drawText(cut(e.fullTitle, p, room), x + 21, y + 20, p);
            TextPaint s = text(regular, 11.5f, textColor(e));
            c.drawText(cut(days > 1 ? dayName(e.first) + ", " + time(e).replace("All", "all") : time(e), s, room), x + 21, y + 36, s);
            hits.add(new Hit(new RectF(x, y, x + w, y + ROW), Target.EVENT, null, e));
            y += ROW + GAP;
        }
    }

    // ---- Small month

    private void miniMonth(YearMonth month, float x, float y, float w, float h, boolean dots) {
        TextPaint head = text(bold, 12, red);
        float cell = w / 7;
        c.drawText(cut(month.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault()).toUpperCase(Locale.getDefault()), head, w), x + cell / 2 - 4, y + 11, head);
        int weeks = weeks(month);
        float top = y + 19, rowHeight = Math.min((h - 19) / (weeks + 1), 38), size = Math.min(Math.min(cell * 0.5f, rowHeight * 0.62f), 13);
        LocalDate start = gridStart(month);
        TextPaint p = text(semibold, Math.min(size, 10.5f), soft);
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 7; i++)
            c.drawText(start.plusDays(i).getDayOfWeek().getDisplayName(TextStyle.NARROW_STANDALONE, Locale.getDefault()), x + cell * (i + 0.5f), top + rowHeight / 2 + 4, p);
        dots &= rowHeight > 23;
        for (int i = 0; i < weeks * 7; i++) {
            LocalDate day = start.plusDays(i);
            if (!YearMonth.from(day).equals(month)) continue;
            float cx = x + cell * (i % 7 + 0.5f), cy = top + rowHeight * (i / 7 + 1.5f) - (dots ? 3 : 0);
            boolean now = day.equals(data.today);
            if (now) {
                fill.setColor(red);
                c.drawCircle(cx, cy, Math.min(size * 0.92f, Math.min(cell, rowHeight) / 2), fill);
            }
            TextPaint number = text(now ? bold : semibold, size, now ? Color.WHITE : i % 7 > 4 ? soft : ink);
            number.setTextAlign(Paint.Align.CENTER);
            c.drawText(String.valueOf(day.getDayOfMonth()), cx, cy - (number.ascent() + number.descent()) / 2, number);
            if (dots) {
                List<Event> on = new ArrayList<>();
                for (Event e : data.inMonth) if (!day.isBefore(e.first) && !day.isAfter(e.last) && on.size() < 3) on.add(e);
                float dx = cx - (on.size() - 1) * 2.75f;
                for (Event e : on) {
                    fill.setColor(color(e));
                    c.drawCircle(dx, cy + size * 0.92f + 3.2f, 1.9f, fill);
                    dx += 5.5f;
                }
                hits.add(new Hit(new RectF(cx - cell / 2, cy - rowHeight / 2 + 3, cx + cell / 2, cy + rowHeight / 2 + 3), Target.DAY, day, null));
            }
        }
    }

    // ---- Day, hour by hour

    private void day(float w, float h) {
        TextPaint head = text(bold, 20, ink);
        head.setLetterSpacing(-0.02f);
        String name = data.today.getDayOfWeek().getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault());
        String date = " " + data.today.format(DateTimeFormatter.ofPattern(w > 300 ? "d MMMM" : "d MMM"));
        c.drawText(name, 16, 38, head);
        float x = 16 + head.measureText(name);
        head.setColor(red);
        if (x + head.measureText(date) < w - 56) c.drawText(date, x, 38, head);
        hit(0, 9, w - 50, 53, Target.DAY, data.today);
        button(w - 30, 31, Target.ADD);

        List<Event> allDay = new ArrayList<>(), timed = new ArrayList<>();
        long midnight = millis(data.today), tomorrow = millis(data.today.plusDays(1));
        for (Event e : data.inMonth) {
            boolean covers = e.allDay ? !e.first.isAfter(data.today) && !e.last.isBefore(data.today) : e.begin < tomorrow && e.end > midnight;
            // One that fills the whole day would hide the hours, so it goes on top with the all-day ones.
            if (covers) (e.allDay || e.begin <= midnight && e.end >= tomorrow ? allDay : timed).add(e);
        }
        float top = 60;
        if (!allDay.isEmpty()) {
            int show = Math.min(allDay.size(), 2);
            float each = (w - 32 - (show - 1) * 6) / show;
            for (int i = 0; i < show; i++) {
                Event e = allDay.get(i);
                float left = 16 + i * (each + 6);
                box(left, top, left + each, top + 24, 7, tint(e));
                TextPaint p = text(semibold, 12, textColor(e));
                String more = i == 1 && allDay.size() > 2 ? "+" + (allDay.size() - 2) : "";
                c.drawText(cut(e.fullTitle, p, each - 16 - p.measureText(more)), left + 8, top + 16.5f, p);
                p.setTextAlign(Paint.Align.RIGHT);
                c.drawText(more, left + each - 8, top + 16.5f, p);
                hits.add(new Hit(new RectF(left, top, left + each, top + 24), Target.EVENT, null, e));
            }
            top += 32;
        }

        float bottom = h - 10, hour = 42;
        int count = Math.max(3, Math.min(24, (int) ((bottom - top - 8) / hour)));
        hour = (bottom - top - 8) / count;
        LocalDateTime now = LocalDateTime.ofInstant(Instant.ofEpochMilli(data.now), ZoneId.systemDefault());
        int from = Math.max(0, Math.min(24 - count, now.getHour() - 1));
        float left = 58, right = w - 16, y0 = top + 8;
        TextPaint label = text(regular, 11, soft);
        label.setTextAlign(Paint.Align.RIGHT);
        for (int i = 0; i <= count; i++) {
            float y = y0 + i * hour;
            rule(left, y, right - left);
            if (i < count) c.drawText(hour(from + i), left - 8, y + 4, label);
        }

        c.save();
        c.clipRect(0, y0, w, bottom);
        timed.sort((a, b) -> Long.compare(a.begin, b.begin));
        for (int i = 0; i < timed.size(); ) { // a run of events that overlap shares the width
            int j = i;
            long end = timed.get(i).end;
            List<Long> ends = new ArrayList<>();
            List<Integer> column = new ArrayList<>();
            while (j < timed.size() && (j == i || timed.get(j).begin < end)) {
                Event e = timed.get(j++);
                end = Math.max(end, e.end);
                int k = 0;
                while (k < ends.size() && ends.get(k) > e.begin) k++;
                if (k == ends.size()) ends.add(e.end); else ends.set(k, e.end);
                column.add(k);
            }
            float each = (right - left) / ends.size();
            for (int n = i; n < j; n++) {
                Event e = timed.get(n);
                float a = y0 + (hours(Math.max(e.begin, midnight), midnight) - from) * hour, b = y0 + (hours(Math.min(e.end, tomorrow), midnight) - from) * hour;
                b = Math.max(b, a + 20);
                if (b <= y0 + 2 || a >= bottom) continue;
                float l = left + column.get(n - i) * each + 1, r = l + each - 2;
                a += 1;
                b -= 1;
                box(l, a, r, b, 6, dark ? GROUND_DARK : GROUND_LIGHT);
                box(l, a, r, b, 6, tint(e));
                box(l, a, l + 3.5f, b, 1.75f, color(e));
                float t = Math.max(a, y0);
                TextPaint p = text(semibold, 12.5f, textColor(e));
                if (b - t > 15) c.drawText(cut(e.fullTitle, p, r - l - 14), l + 9, t + 13.5f, p);
                TextPaint s = text(regular, 11, textColor(e));
                if (b - t > 32) c.drawText(cut(time(e), s, r - l - 14), l + 9, t + 28, s);
                hits.add(new Hit(new RectF(l, t, r, Math.min(b, bottom)), Target.EVENT, null, e));
            }
            i = j;
        }
        float at = y0 + (hours(data.now, midnight) - from) * hour;
        fill.setColor(red);
        c.drawRect(left, at - 0.75f, right, at + 0.75f, fill);
        c.drawCircle(left, at, 3.5f, fill);
        c.restore();
    }

    // ---- Parts

    private void button(float cx, float cy, Target target) {
        fill.setColor(target == Target.ADD ? red : dark ? 0x1AFFFFFF : 0x0F000000);
        c.drawCircle(cx, cy, 15, fill);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(target == Target.ADD ? Color.WHITE : ink);
        Path path = new Path();
        if (target == Target.ADD) {
            path.moveTo(cx, cy - 5.5f);
            path.lineTo(cx, cy + 5.5f);
            path.moveTo(cx - 5.5f, cy);
            path.lineTo(cx + 5.5f, cy);
        } else {
            float d = target == Target.NEXT ? 1 : -1;
            path.moveTo(cx - 2 * d, cy - 4.7f);
            path.lineTo(cx + 2.7f * d, cy);
            path.lineTo(cx - 2 * d, cy + 4.7f);
        }
        c.drawPath(path, p);
        hit(cx - 19, cy - 22, cx + 19, cy + 22, target);
    }

    private void hit(float l, float t, float r, float b, Target target) { hits.add(new Hit(new RectF(l, t, r, b), target, null, null)); }

    private void hit(float l, float t, float r, float b, Target target, LocalDate day) { hits.add(new Hit(new RectF(l, t, r, b), target, day, null)); }

    private void label(String words, float x, float base, int color) { c.drawText(words, x, base, text(semibold, 12, color)); }

    private void rule(float x, float y, float w) {
        fill.setColor(line);
        c.drawRect(x, y, x + w, y + 0.7f, fill);
    }

    private void box(float l, float t, float r, float b, float radius, int color) {
        fill.setColor(color);
        c.drawRoundRect(l, t, r, b, radius, radius, fill);
    }

    private static String cut(String words, TextPaint p, float room) { return TextUtils.ellipsize(words, p, Math.max(0, room), TextUtils.TruncateAt.END).toString(); }

    private static long millis(LocalDate day) { return day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(); }

    private static float hours(long at, long midnight) { return (at - midnight) / 3_600_000f; }

    private String hour(int hour) {
        return LocalTime.of(hour % 24, 0).format(DateTimeFormatter.ofPattern(DateFormat.is24HourFormat(context) ? "HH:mm" : "h a"));
    }

    private String dayName(LocalDate day) {
        long away = ChronoUnit.DAYS.between(data.today, day);
        return away == 0 ? "Today" : away == 1 ? "Tomorrow" : day.format(DateTimeFormatter.ofPattern("EEE d MMM"));
    }

    String time(Event e) {
        if (e.allDay) return "All day";
        java.text.DateFormat f = DateFormat.getTimeFormat(context);
        return f.format(new Date(e.begin)) + " \u2013 " + f.format(new Date(e.end));
    }
}
