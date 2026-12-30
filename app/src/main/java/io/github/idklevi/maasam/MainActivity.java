package io.github.idklevi.maasam;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.Map;

/** The gallery: every widget as it will look, with a button to add it. */
public class MainActivity extends Activity {
    private static final int LIGHT_BARS = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
    private final Map<Style, ImageView> pictures = new EnumMap<>(Style.class);
    private LinearLayout ask;
    private float density, fullWidth, smallWidth;
    private boolean dark;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        density = getResources().getDisplayMetrics().density;
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        fullWidth = Math.min(getResources().getConfiguration().screenWidthDp - 40, 400);
        smallWidth = (fullWidth - 16) / 2;

        LinearLayout page = column();
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(px(20), px(20), px(20), px(32));
        TextView name = text("Maasam", 34, R.font.inter_bold, R.color.ink);
        name.setLetterSpacing(-0.02f);
        name.setAccessibilityHeading(true);
        page.addView(name, wide(0));
        page.addView(text("Calendar widgets for your Home screen", 15, R.font.inter_regular, R.color.soft), wide(2));

        ask = column();
        ask.setPadding(px(18), px(16), px(18), px(18));
        ask.setBackground(shape(getColor(R.color.bg), 22));
        ask.addView(text("See your own events", 17, R.font.inter_semibold, R.color.ink));
        TextView why = text("These previews use example events. Maasam reads the calendars on this phone and has no internet access, so nothing leaves it.", 14, R.font.inter_regular, R.color.soft);
        why.setPadding(0, px(4), 0, px(14));
        ask.addView(why);
        ask.addView(button("Allow calendar", v -> requestPermissions(new String[] {Manifest.permission.READ_CALENDAR}, 1)));
        page.addView(ask, wide(20));

        LinearLayout pair = null;
        for (Style style : Style.values()) {
            LinearLayout card = card(style);
            if (!style.small()) {
                page.addView(card, wide(32));
                pair = null;
            } else if (pair == null) {
                pair = new LinearLayout(this);
                page.addView(pair, wide(32));
                pair.addView(card, new LinearLayout.LayoutParams(px(smallWidth), -2));
            } else {
                LinearLayout.LayoutParams second = new LinearLayout.LayoutParams(px(smallWidth), -2);
                second.setMarginStart(px(16));
                pair.addView(card, second);
            }
        }
        TextView tip = text("To resize a widget, touch and hold it on your Home screen, then drag its edges.", 13, R.font.inter_regular, R.color.soft);
        tip.setGravity(Gravity.CENTER);
        page.addView(tip, wide(36));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(getColor(R.color.page));
        scroll.addView(page);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        setContentView(scroll);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().getInsetsController().setSystemBarsAppearance(dark ? 0 : LIGHT_BARS, LIGHT_BARS);
    }

    @Override protected void onResume() {
        super.onResume();
        boolean allowed = Widgets.allowed(this);
        ask.setVisibility(allowed ? View.GONE : View.VISIBLE);
        new Thread(() -> {
            StylePainter.Data data = data(allowed);
            StylePainter painter = new StylePainter(this, dark);
            for (Style style : Style.values()) {
                Bitmap picture = painter.paint(style, width(style), height(style), density, true, data);
                runOnUiThread(() -> pictures.get(style).setImageBitmap(picture));
            }
            if (allowed) Widgets.updateAll(getApplicationContext());
        }).start();
    }

    private StylePainter.Data data(boolean allowed) {
        StylePainter.Data data = new StylePainter.Data();
        data.today = LocalDate.now();
        data.month = YearMonth.from(data.today);
        // The example day is seen in the morning, with its events still to come.
        data.now = allowed ? System.currentTimeMillis() : data.today.atTime(9, 15).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        LocalDate start = MonthPainter.gridStart(data.month);
        data.inMonth = allowed ? Event.load(this, start, start.plusDays(MonthPainter.weeks(data.month) * 7L - 1)) : Event.sample(data.today);
        data.upcoming = allowed ? Event.upcoming(this, data.today, data.now) : Event.sampleUpcoming(data.today, data.now);
        return data;
    }

    private float width(Style style) { return style.small() ? smallWidth : fullWidth; }

    private float height(Style style) { return style.small() ? smallWidth : style.height; }

    private LinearLayout card(Style style) {
        LinearLayout card = column();
        ImageView picture = new ImageView(this);
        picture.setContentDescription(style.title + " preview");
        pictures.put(style, picture);
        card.addView(picture, new LinearLayout.LayoutParams(px(width(style)), px(height(style))));
        LinearLayout words = column();
        words.addView(text(style.title, 16, R.font.inter_semibold, R.color.ink));
        words.addView(text(style.about, 13, R.font.inter_regular, R.color.soft));
        TextView add = button("Add", v -> add(style));
        add.setContentDescription("Add " + style.title);
        if (style.small()) {
            card.addView(words, margins(-1, 12));
            card.addView(add, margins(-2, 10));
        } else {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(add);
            card.addView(row, margins(-1, 12));
        }
        return card;
    }

    private void add(Style style) {
        AppWidgetManager manager = getSystemService(AppWidgetManager.class);
        if (!manager.isRequestPinAppWidgetSupported() || !manager.requestPinAppWidget(new ComponentName(this, style.provider), null, null))
            Toast.makeText(this, "Touch and hold your Home screen, tap Widgets, and pick Maasam.", Toast.LENGTH_LONG).show();
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        // Refused twice: Android shows no more dialogs, only Settings can allow it.
        if (!Widgets.allowed(this) && results.length > 0 && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR))
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
    }

    private int px(float dp) { return Math.round(dp * density); }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private LinearLayout.LayoutParams wide(int top) { return margins(px(fullWidth), top); }

    private LinearLayout.LayoutParams margins(int width, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, -2);
        p.topMargin = px(top);
        return p;
    }

    private TextView text(String words, int size, int font, int color) {
        TextView view = new TextView(this);
        Typeface face = getResources().getFont(font);
        view.setText(words);
        view.setTextSize(size);
        view.setTypeface(face);
        view.setTextColor(getColor(color));
        return view;
    }

    private TextView button(String words, View.OnClickListener tap) {
        TextView view = text(words, 15, R.font.inter_semibold, R.color.on_red);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(px(48) - px(8));
        view.setPadding(px(20), px(8), px(20), px(8));
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), shape(getColor(R.color.action), 24), null));
        view.setOnClickListener(tap);
        view.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
        return view;
    }

    private GradientDrawable shape(int color, float radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(px(radius));
        return shape;
    }
}
