package dev.monthwidget;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Two steps: allow the calendar, then place the widget. */
public class MainActivity extends Activity {
    private TextView words;
    private Button button;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        int pad = Math.round(28 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(pad, pad, pad, pad);
        words = new TextView(this);
        words.setTextSize(18);
        words.setGravity(Gravity.CENTER);
        words.setPadding(0, 0, 0, pad);
        button = new Button(this);
        root.addView(words);
        root.addView(button, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        if (!MonthWidget.allowed(this)) {
            words.setText("The widget reads the calendars on this phone. Nothing leaves it: the app has no internet access.");
            button.setText("Allow calendar");
            button.setOnClickListener(v -> requestPermissions(new String[] {Manifest.permission.READ_CALENDAR}, 1));
            return;
        }
        new Thread(() -> MonthWidget.updateAll(getApplicationContext())).start();
        AppWidgetManager manager = getSystemService(AppWidgetManager.class);
        words.setText("Ready. Add the widget, then touch and hold it to resize.");
        button.setText("Add to Home screen");
        button.setOnClickListener(v -> {
            if (!manager.isRequestPinAppWidgetSupported() || !manager.requestPinAppWidget(new ComponentName(this, MonthWidget.class), null, null))
                words.setText("Touch and hold your Home screen, tap Widgets, and pick Almanac.");
        });
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        // Refused twice: Android shows no more dialogs, only Settings can allow it.
        if (!MonthWidget.allowed(this) && results.length > 0 && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR))
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
    }
}
