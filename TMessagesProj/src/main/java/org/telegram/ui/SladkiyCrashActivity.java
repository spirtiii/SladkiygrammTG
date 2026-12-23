package org.telegram.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.SladkiyCandy;
import org.telegram.messenger.SladkiyCrash;

/**
 * SladkiyGram: отчёт, когда приложение падает прямо при запуске и обычное окно показать негде.
 * Живёт в отдельном процессе, поэтому только стандартные виджеты Android, ничего из Telegram.
 */
public class SladkiyCrashActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(SladkiyCandy.DARK);
        root.setPadding(pad, pad, pad, pad);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(pad, pad + insets.getSystemWindowInsetTop(), pad, pad + insets.getSystemWindowInsetBottom());
            return insets;
        });

        root.addView(text("SladkiyGram не запускается", 22, 0xFFFFFFFF));
        boolean safe = org.telegram.messenger.SladkiyPluginGuard.isOnFor(this); // плагины уже выключены: можно пробовать снова
        TextView hint = text((safe ? "Плагины выключены: возможно, дело в них. Попробуй запустить ещё раз. Если не поможет, скопируй" : "Скопируй") + " отчёт и пришли его разработчику: там видно, что сломалось. Сам он никуда не отправляется.", 15, 0xCCFFFFFF);
        hint.setPadding(0, pad / 3, 0, pad / 2);
        root.addView(hint);

        TextView report = text(SladkiyCrash.text(this), 11, 0xB3FFFFFF);
        report.setTypeface(android.graphics.Typeface.MONOSPACE);
        report.setTextIsSelectable(true);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(report);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        Button copy = new Button(this);
        copy.setText("Скопировать отчёт");
        copy.setAllCaps(false);
        copy.setOnClickListener(v -> {
            SladkiyCrash.copy(this);
            copy.setText("Скопировано");
        });
        root.addView(copy);
        Button again = new Button(this);
        again.setText(safe ? "Запустить без плагинов" : "Попробовать запустить");
        again.setAllCaps(false);
        again.setOnClickListener(v -> {
            Intent intent = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (intent != null) startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
        });
        root.addView(again);
        setContentView(root);
    }

    private TextView text(String s, int size, int color) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setGravity(Gravity.START);
        return v;
    }
}
