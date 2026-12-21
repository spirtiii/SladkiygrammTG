package org.telegram.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import static org.telegram.messenger.AndroidUtilities.dp;

/** SladkiyGram: короткая заставка при холодном запуске (выключается в «Анимациях»). */
final class SladkiySplash {
    static final String KEY = "splash";
    private static boolean shown;

    static void show(Activity activity) {
        if (shown) return;
        shown = true;
        if (!org.telegram.messenger.SladkiyFeatures.bool(KEY, true)) return;
        if (android.os.Build.VERSION.SDK_INT >= 26 && !android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        FrameLayout root = new FrameLayout(activity);
        root.setImportantForAccessibility(FrameLayout.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        root.setClickable(true);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xff241442, 0xff512d89, 0xff301e60}));
        ImageView icon = new ImageView(activity);
        icon.setImageDrawable(activity.getApplicationInfo().loadIcon(activity.getPackageManager()));
        FrameLayout.LayoutParams image = new FrameLayout.LayoutParams(dp(108), dp(108), Gravity.CENTER);
        image.bottomMargin = dp(50);
        root.addView(icon, image);
        TextView name = new TextView(activity);
        name.setText("SladkiyGram");
        name.setTextSize(27);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setTextColor(0xffffffff);
        FrameLayout.LayoutParams text = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        text.topMargin = dp(136);
        root.addView(name, text);
        activity.addContentView(root, new ViewGroup.LayoutParams(-1, -1));
        icon.setScaleX(.64f);
        icon.setScaleY(.64f);
        icon.setRotation(-14);
        name.setAlpha(0f);
        name.setTranslationY(dp(12));
        icon.animate().scaleX(1).scaleY(1).rotation(0).setDuration(410).setInterpolator(new OvershootInterpolator(1.35f)).start();
        name.animate().alpha(1).translationY(0).setDuration(270).setStartDelay(110).start();
        root.animate().alpha(0).setStartDelay(530).setDuration(190).withEndAction(() -> {
            if (root.getParent() instanceof ViewGroup) ((ViewGroup) root.getParent()).removeView(root);
        }).start();
    }
}
