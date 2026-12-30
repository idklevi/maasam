package io.github.idklevi.maasam;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

/**
 * Debug builds only. "--es pin DAY" asks the launcher to add that widget;
 * with no extra it writes the widget picker's preview images to files/previews (see tools/previews.sh).
 */
public class DevActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String pin = getIntent().getStringExtra("pin");
        if (pin != null) {
            getSystemService(AppWidgetManager.class).requestPinAppWidget(new ComponentName(this, Style.valueOf(pin).provider), null, null);
            return;
        }
        StylePainter.Data data = new StylePainter.Data();
        data.today = LocalDate.of(2027, 1, 13);
        data.month = YearMonth.from(data.today);
        data.now = data.today.atTime(9, 15).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        data.inMonth = Event.sample(data.today);
        data.upcoming = Event.sampleUpcoming(data.today, data.now);
        for (boolean dark : new boolean[] {false, true}) {
            File folder = new File(getFilesDir(), dark ? "previews/drawable-night-nodpi" : "previews/drawable-nodpi");
            folder.mkdirs();
            for (Style style : Style.values()) {
                String name = getResources().getResourceEntryName(info(style).previewImage);
                try (OutputStream out = new FileOutputStream(new File(folder, name + ".png"))) {
                    new StylePainter(this, dark).paint(style, style.width, style.height, 2, true, data).compress(Bitmap.CompressFormat.PNG, 100, out);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
        }
        Log.i("Maasam", "previews written");
        finish();
    }

    private android.appwidget.AppWidgetProviderInfo info(Style style) {
        for (android.appwidget.AppWidgetProviderInfo i : getSystemService(AppWidgetManager.class).getInstalledProvidersForPackage(getPackageName(), null))
            if (i.provider.getClassName().equals(style.provider.getName())) return i;
        throw new IllegalStateException(style.name());
    }
}
