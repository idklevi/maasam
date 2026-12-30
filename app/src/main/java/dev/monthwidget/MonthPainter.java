package dev.monthwidget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.text.TextPaint;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Paints the title and the month grid. Launchers refuse custom fonts in widget text, so both are pictures. */
final class MonthPainter {
    /** Width of the grid in the design; every length below is in these units. */
    private static final float DESIGN_WIDTH = 491f;
    static final int WEEKDAY_ROW_DP = 24;
    private static final int[] DARK_KINDS = {0xFF3B9DFF, 0xFF30D158, 0xFF40C8E0}, LIGHT_KINDS = {0xFF007AFF, 0xFF34C759, 0xFF30B0C7};
    private static final int[] DARK_TEXT = {0xFF9FD0FF, 0xFF90ECAA, 0xFF9BE6F3}, LIGHT_TEXT = {0xFF0050A8, 0xFF12652B, 0xFF0B5C6B};

    private final boolean dark;
    private final float density;
    private final Typeface semibold, bold;
    private final int ink, soft, off, line, red;

    MonthPainter(Context context, boolean dark) {
        this.dark = dark;
        density = context.getResources().getDisplayMetrics().density;
        semibold = context.getResources().getFont(R.font.inter_semibold);
        bold = context.getResources().getFont(R.font.inter_bold);
        ink = dark ? 0xFFFFFFFF : 0xFF000000;
        soft = dark ? 0xFF98989F : 0xFF75757C;
        off = dark ? 0xFF5A5A5F : 0xFFB9B9BF;
        line = dark ? 0x17FFFFFF : 0x1A000000;
        red = dark ? 0xFFFF453A : 0xFFFF3B30;
    }

    static LocalDate gridStart(YearMonth month) {
        LocalDate first = month.atDay(1);
        return first.minusDays(first.getDayOfWeek().getValue() - 1); // Monday
    }

    static int weeks(YearMonth month) {
        return (int) ((month.atEndOfMonth().toEpochDay() - gridStart(month).toEpochDay()) / 7) + 1;
    }

    Bitmap title(YearMonth month, float widthDp) {
        Bitmap bitmap = Bitmap.createBitmap(Math.round(widthDp * density), Math.round(44 * density), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        TextPaint p = text(bold, 20 * density, ink);
        p.setLetterSpacing(-0.02f);
        String name = month.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault());
        String year = " " + month.getYear();
        float left = 5 * density, room = bitmap.getWidth() - left;
        if (p.measureText(name + year) > room) name = month.getMonth().getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault());
        float base = bitmap.getHeight() / 2f - (p.ascent() + p.descent()) / 2;
        canvas.drawText(name, left, base, p);
        float x = left + p.measureText(name);
        p.setColor(red);
        canvas.drawText(year, x, base, p);
        return bitmap;
    }

    Bitmap grid(YearMonth month, LocalDate today, List<Event> events, float widthDp, float heightDp) {
        Bitmap bitmap = Bitmap.createBitmap(Math.round(widthDp * density), Math.round(heightDp * density), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        float k = Math.min(bitmap.getWidth() / DESIGN_WIDTH, density); // on tablets, stop growing the type
        float cell = bitmap.getWidth() / 7f, top = WEEKDAY_ROW_DP * density;
        int weeks = weeks(month);
        float rowHeight = (bitmap.getHeight() - top) / weeks;
        LocalDate start = gridStart(month);

        TextPaint head = text(semibold, 13 * k, soft);
        head.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 7; i++) {
            String day = start.plusDays(i).getDayOfWeek().getDisplayName(TextStyle.NARROW_STANDALONE, Locale.getDefault());
            c.drawText(day, cell * (i + 0.5f), top / 2 - (head.ascent() + head.descent()) / 2, head);
        }
        for (int w = 0; w < weeks; w++) week(c, month, today, start.plusDays(7L * w), events, cell, top + w * rowHeight, rowHeight, k);
        return bitmap;
    }

    private void week(Canvas c, YearMonth month, LocalDate today, LocalDate monday, List<Event> all, float cell, float y, float height, float k) {
        // A month of 6 weeks has low rows: tighten them so that two events still fit.
        float tight = Math.max(0.84f, Math.min(1, height / (78 * k)));
        float numbers = 31 * k * tight, pill = 21 * k * tight, step = 23 * k * tight;
        Paint rule = new Paint();
        rule.setColor(line);
        c.drawRect(0, y, cell * 7, y + Math.max(1, density / 2), rule);

        TextPaint number = text(semibold, 17 * k * tight, ink);
        number.setTextAlign(Paint.Align.CENTER);
        float middle = y + 16.5f * k * tight;
        for (int i = 0; i < 7; i++) {
            LocalDate day = monday.plusDays(i);
            float x = cell * (i + 0.5f);
            number.setColor(!YearMonth.from(day).equals(month) ? off : i > 4 ? soft : ink);
            if (day.equals(today)) {
                Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
                disc.setColor(red);
                c.drawCircle(x, middle, 13.5f * k * tight, disc);
                number.setColor(Color.WHITE);
            }
            c.drawText(String.valueOf(day.getDayOfMonth()), x, middle - (number.ascent() + number.descent()) / 2, number);
        }

        int lanes = Math.max(1, (int) ((height - numbers - 2 * k + (step - pill)) / step));
        List<Event> events = new ArrayList<>();
        int[] count = new int[7];
        for (Event e : all) {
            if (e.last.isBefore(monday) || e.first.isAfter(monday.plusDays(6))) continue;
            events.add(e);
            for (int i = from(e, monday); i <= to(e, monday); i++) count[i]++;
        }
        // Where a day has more than fits, its last lane says how many more.
        int[] room = new int[7], hidden = new int[7];
        for (int i = 0; i < 7; i++) room[i] = count[i] > lanes ? lanes - 1 : lanes;
        // Events that began in an earlier week come first and stay on top.
        events.sort((a, b) -> Boolean.compare(b.first.isBefore(monday), a.first.isBefore(monday)));
        boolean[][] taken = new boolean[7][lanes];
        for (Event e : events) {
            int a = from(e, monday), b = to(e, monday), lane = 0;
            search:
            for (; lane < lanes; lane++) {
                for (int i = a; i <= b; i++) if (lane >= room[i] || taken[i][lane]) continue search;
                break;
            }
            if (lane == lanes) {
                for (int i = a; i <= b; i++) hidden[i]++;
                continue;
            }
            for (int i = a; i <= b; i++) taken[i][lane] = true;
            boolean two = a == b && count[a] == 1 && lanes > 1 && e.kind != Event.BIRTHDAY;
            pill(c, e, cell * a + 1.5f * k, cell * (b + 1) - 1.5f * k, y + numbers + lane * step, pill, two ? pill + step * 0.7f : 0, k * tight);
        }
        TextPaint more = text(semibold, 11.5f * k * tight, soft);
        for (int i = 0; i < 7; i++) {
            if (hidden[i] == 0) continue;
            int lane = lanes - 1;
            while (lane > 0 && !taken[i][lane - 1]) lane--;
            float at = y + numbers + lane * step + pill / 2 - (more.ascent() + more.descent()) / 2;
            c.drawText("+" + hidden[i], cell * i + 6.5f * k, at, more);
        }
    }

    private static int from(Event e, LocalDate monday) { return (int) Math.max(0, e.first.toEpochDay() - monday.toEpochDay()); }

    private static int to(Event e, LocalDate monday) { return (int) Math.min(6, e.last.toEpochDay() - monday.toEpochDay()); }

    /** @param tall height to use when the title needs a second line, or 0 if there is room for one line only */
    private void pill(Canvas c, Event e, float left, float right, float top, float height, float tall, float k) {
        int base = e.customColor != 0 ? e.customColor | 0xFF000000 : (dark ? DARK_KINDS : LIGHT_KINDS)[e.kind];
        int textColor = e.customColor != 0 ? mix(base, dark ? Color.WHITE : Color.BLACK, 0.55f) : (dark ? DARK_TEXT : LIGHT_TEXT)[e.kind];
        TextPaint p = text(semibold, 12.5f * k, textColor);
        p.setLetterSpacing(-0.015f);
        float cake = e.kind == Event.BIRTHDAY ? 11 * k : 0, textLeft = left + 5 * k + cake;
        String[] lines = fit(e.title, p, right - 2.5f * k - textLeft, tall > 0 ? 2 : 1, 11 * k);
        float bottom = top + (lines.length == 2 ? tall : height);

        Paint box = new Paint(Paint.ANTI_ALIAS_FLAG);
        float radius = 6 * k;
        if (e.invited) {
            float w = 1.5f * k;
            box.setStyle(Paint.Style.STROKE);
            box.setStrokeWidth(w);
            box.setColor(base);
            c.drawRoundRect(left + w / 2, top + w / 2, right - w / 2, bottom - w / 2, radius, radius, box);
        } else {
            box.setColor(base & 0xFFFFFF | (dark ? 0x45000000 : 0x28000000));
            c.drawRoundRect(left, top, right, bottom, radius, radius, box);
        }
        float lineHeight = (bottom - top - 5 * k) / lines.length;
        for (int i = 0; i < lines.length; i++) {
            float base2 = top + 2.5f * k + lineHeight * (i + 0.5f) - (p.ascent() + p.descent()) / 2;
            c.drawText(lines[i], textLeft, base2, p);
        }
        if (cake > 0) cake(c, left + 5 * k, (top + bottom) / 2 - 4.5f * k, 9 * k / 12, textColor);
    }

    /** Whole words only, as many as fit. A word that is too long for its line gets smaller type, then dots. */
    static String[] fit(String title, TextPaint p, float width, int maxLines, float minSize) {
        // Separators carry nothing once the title is cut: "CS101 - Algebra" reads "CS101 / Algebra".
        List<String> words = new ArrayList<>(Arrays.asList(title.trim().split("\\s+")));
        if (p.measureText(title) > width) words.removeIf(w -> w.matches("[-\u2013\u2014|:\u00b7\u2022/&]+"));
        if (words.isEmpty()) words.add(title);
        float size = p.getTextSize();
        String longest = words.get(0);
        if (maxLines > 1 && words.size() > 1 && p.measureText(words.get(1)) > p.measureText(longest)) longest = words.get(1);
        while (p.measureText(longest) > width && size > minSize) p.setTextSize(size = Math.max(minSize, size - minSize * 0.03f));
        List<String> lines = new ArrayList<>();
        int next = 0;
        while (next < words.size() && lines.size() < maxLines) {
            String line = words.get(next);
            if (p.measureText(line) > width) {
                lines.add(TextUtils.ellipsize(line, p, width, TextUtils.TruncateAt.END).toString());
                next++;
                break;
            }
            next++;
            while (next < words.size() && p.measureText(line + " " + words.get(next)) <= width) line += " " + words.get(next++);
            lines.add(line);
        }
        if (next < words.size()) { // cut: leave no open bracket or loose punctuation at the end
            int end = lines.size() - 1;
            String tail = lines.get(end);
            if (tail.lastIndexOf('(') > tail.lastIndexOf(')')) tail = tail.substring(0, tail.lastIndexOf('('));
            tail = tail.replaceAll("[\\s:,;|\\-\u2013]+$", "");
            if (!tail.isEmpty()) lines.set(end, tail);
            else if (end > 0) lines.remove(end);
        }
        return lines.toArray(new String[0]);
    }

    private static void cake(Canvas c, float x, float y, float u, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        c.drawRect(x + 5.4f * u, y, x + 6.6f * u, y + 3 * u, p);
        Path tier = new Path();
        float r = u;
        tier.addRoundRect(x + u, y + 4 * u, x + 11 * u, y + 7 * u, new float[] {r, r, r, r, 0, 0, 0, 0}, Path.Direction.CW);
        c.drawPath(tier, p);
        c.drawRect(x, y + 8 * u, x + 12 * u, y + 12 * u, p);
    }

    private static int mix(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    private static TextPaint text(Typeface face, float size, int color) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(face);
        p.setTextSize(size);
        p.setColor(color);
        return p;
    }
}
