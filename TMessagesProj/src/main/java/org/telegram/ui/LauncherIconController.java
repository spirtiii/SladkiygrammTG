package org.telegram.ui;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;

public class LauncherIconController {
    public static void tryFixLauncherIconIfNeeded() {
        for (LauncherIcon icon : LauncherIcon.values()) {
            if (isEnabled(icon)) {
                return;
            }
        }

        setIcon(LauncherIcon.DEFAULT);
    }

    public static boolean isEnabled(LauncherIcon icon) {
        Context ctx = ApplicationLoader.applicationContext;
        int i = ctx.getPackageManager().getComponentEnabledSetting(icon.getComponentName(ctx));
        return i == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || i == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && icon == LauncherIcon.DEFAULT;
    }

    public static void setIcon(LauncherIcon icon) {
        Context ctx = ApplicationLoader.applicationContext;
        PackageManager pm = ctx.getPackageManager();
        for (LauncherIcon i : LauncherIcon.values()) {
            pm.setComponentEnabledSetting(i.getComponentName(ctx), i == icon ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED :
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        }
    }

    public enum LauncherIcon {
        // SladkiyGram: конфеты разных цветов, все бесплатные
        DEFAULT("DefaultIcon", R.mipmap.sg_icon_bg_0, R.mipmap.sg_icon_fg_0, R.string.AppIconDefault),
        VINTAGE("VintageIcon", R.mipmap.sg_icon_bg_6, R.mipmap.sg_icon_fg_6, R.string.AppIconVintage),
        AQUA("AquaIcon", R.mipmap.sg_icon_bg_4, R.mipmap.sg_icon_fg_4, R.string.AppIconAqua),
        PREMIUM("PremiumIcon", R.mipmap.sg_icon_bg_3, R.mipmap.sg_icon_fg_3, R.string.AppIconPremium),
        TURBO("TurboIcon", R.mipmap.sg_icon_bg_5, R.mipmap.sg_icon_fg_5, R.string.AppIconTurbo),
        NOX("NoxIcon", R.mipmap.sg_icon_bg_2, R.mipmap.sg_icon_fg_2, R.string.AppIconNox);

        public final String key;
        public final int background;
        public final int foreground;
        public final int title;
        public final boolean premium;

        private ComponentName componentName;

        public ComponentName getComponentName(Context ctx) {
            if (componentName == null) {
                componentName = new ComponentName(ctx.getPackageName(), "org.telegram.messenger." + key);
            }
            return componentName;
        }

        LauncherIcon(String key, int background, int foreground, int title) {
            this(key, background, foreground, title, false);
        }

        LauncherIcon(String key, int background, int foreground, int title, boolean premium) {
            this.key = key;
            this.background = background;
            this.foreground = foreground;
            this.title = title;
            this.premium = premium;
        }
    }
}
