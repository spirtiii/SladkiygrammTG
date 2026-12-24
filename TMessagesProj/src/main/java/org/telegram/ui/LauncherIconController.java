package org.telegram.ui;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyThemes;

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
        // SladkiyGram: иконок стало много, трогаем только две — новую включаем первой, чтобы приложение не пропадало из списка
        pm.setComponentEnabledSetting(icon.getComponentName(ctx), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        for (LauncherIcon i : LauncherIcon.values()) {
            if (i != icon && isEnabled(i)) {
                pm.setComponentEnabledSetting(i.getComponentName(ctx), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
            }
        }
    }

    /** SladkiyGram: иконка, которая стоит сейчас. */
    public static LauncherIcon current() {
        for (LauncherIcon icon : LauncherIcon.values()) {
            if (isEnabled(icon)) return icon;
        }
        return LauncherIcon.DEFAULT;
    }

    /** SladkiyGram: иконка включённой сладкой темы, null — у темы её нет. */
    public static LauncherIcon ofTheme() {
        int id = SladkiyThemes.currentId();
        if (id == 0) return null;
        for (LauncherIcon icon : LauncherIcon.values()) {
            if (icon.sgTheme == id) return icon;
        }
        return null;
    }

    public enum LauncherIcon {
        // SladkiyGram: конфеты разных цветов, все бесплатные
        DEFAULT("DefaultIcon", R.mipmap.sg_icon_bg_0, R.mipmap.sg_icon_fg_0, R.string.AppIconDefault),
        VINTAGE("VintageIcon", R.mipmap.sg_icon_bg_6, R.mipmap.sg_icon_fg_6, R.string.AppIconVintage),
        AQUA("AquaIcon", R.mipmap.sg_icon_bg_4, R.mipmap.sg_icon_fg_4, R.string.AppIconAqua),
        PREMIUM("PremiumIcon", R.mipmap.sg_icon_bg_3, R.mipmap.sg_icon_fg_3, R.string.AppIconPremium),
        TURBO("TurboIcon", R.mipmap.sg_icon_bg_5, R.mipmap.sg_icon_fg_5, R.string.AppIconTurbo),
        NOX("NoxIcon", R.mipmap.sg_icon_bg_2, R.mipmap.sg_icon_fg_2, R.string.AppIconNox),
        // под каждую сладкую тему, рисует их sladkiy/art/launcher.js
        SG_NEWYEAR(75, "SgNewyearIcon", R.mipmap.sg_bg_newyear, R.mipmap.sg_fg_newyear),
        SG_SPACE(61, "SgSpaceIcon", R.mipmap.sg_bg_space, R.mipmap.sg_fg_space),
        SG_SUNSET(62, "SgSunsetIcon", R.mipmap.sg_bg_sunset, R.mipmap.sg_fg_sunset),
        SG_DARK(63, "SgDarkIcon", R.mipmap.sg_bg_dark, R.mipmap.sg_fg_dark),
        SG_BLUEBERRY(64, "SgBlueberryIcon", R.mipmap.sg_bg_blueberry, R.mipmap.sg_fg_blueberry),
        SG_NEON(65, "SgNeonIcon", R.mipmap.sg_bg_neon, R.mipmap.sg_fg_neon),
        SG_LIGHT(66, "SgLightIcon", R.mipmap.sg_bg_light, R.mipmap.sg_fg_light),
        SG_CANDY(67, "SgCandyIcon", R.mipmap.sg_bg_candy, R.mipmap.sg_fg_candy),
        SG_CARAMEL(68, "SgCaramelIcon", R.mipmap.sg_bg_caramel, R.mipmap.sg_fg_caramel),
        SG_MINT(69, "SgMintIcon", R.mipmap.sg_bg_mint, R.mipmap.sg_fg_mint),
        SG_PEACH(70, "SgPeachIcon", R.mipmap.sg_bg_peach, R.mipmap.sg_fg_peach),
        SG_SAKURA(76, "SgSakuraIcon", R.mipmap.sg_bg_sakura, R.mipmap.sg_fg_sakura),
        SG_OCEAN(77, "SgOceanIcon", R.mipmap.sg_bg_ocean, R.mipmap.sg_fg_ocean),
        SG_HALLOWEEN(78, "SgHalloweenIcon", R.mipmap.sg_bg_halloween, R.mipmap.sg_fg_halloween),
        SG_AURORA(79, "SgAuroraIcon", R.mipmap.sg_bg_aurora, R.mipmap.sg_fg_aurora),
        SG_RAIN(80, "SgRainIcon", R.mipmap.sg_bg_rain, R.mipmap.sg_fg_rain),
        SG_STRAWBERRY(81, "SgStrawberryIcon", R.mipmap.sg_bg_strawberry, R.mipmap.sg_fg_strawberry),
        SG_AUTUMN(82, "SgAutumnIcon", R.mipmap.sg_bg_autumn, R.mipmap.sg_fg_autumn),
        SG_WATERMELON(83, "SgWatermelonIcon", R.mipmap.sg_bg_watermelon, R.mipmap.sg_fg_watermelon),
        SG_LAVENDER(84, "SgLavenderIcon", R.mipmap.sg_bg_lavender, R.mipmap.sg_fg_lavender),
        SG_COTTON(85, "SgCottonIcon", R.mipmap.sg_bg_cotton, R.mipmap.sg_fg_cotton),
        SG_MATCHA(86, "SgMatchaIcon", R.mipmap.sg_bg_matcha, R.mipmap.sg_fg_matcha),
        SG_TOKYO(87, "SgTokyoIcon", R.mipmap.sg_bg_tokyo, R.mipmap.sg_fg_tokyo),
        SG_DESERT(88, "SgDesertIcon", R.mipmap.sg_bg_desert, R.mipmap.sg_fg_desert),
        SG_PARK(89, "SgParkIcon", R.mipmap.sg_bg_park, R.mipmap.sg_fg_park),
        SG_JUNGLE(90, "SgJungleIcon", R.mipmap.sg_bg_jungle, R.mipmap.sg_fg_jungle),
        SG_CAFE(91, "SgCafeIcon", R.mipmap.sg_bg_cafe, R.mipmap.sg_fg_cafe),
        SG_PIXEL(92, "SgPixelIcon", R.mipmap.sg_bg_pixel, R.mipmap.sg_fg_pixel),
        SG_CASTLE(93, "SgCastleIcon", R.mipmap.sg_bg_castle, R.mipmap.sg_fg_castle);

        public final String key;
        public final int background;
        public final int foreground;
        public final int title;
        public final boolean premium;
        /** Номер сладкой темы, 0 — обычная иконка. */
        public final int sgTheme;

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

        LauncherIcon(int sgTheme, String key, int background, int foreground) {
            this.key = key;
            this.background = background;
            this.foreground = foreground;
            this.title = 0;
            this.premium = false;
            this.sgTheme = sgTheme;
        }

        /** Имя под иконкой: у иконки темы — название темы. */
        public String sgName() {
            return sgTheme != 0 ? SladkiyThemes.name(sgTheme) : LocaleController.getString(title);
        }

        LauncherIcon(String key, int background, int foreground, int title, boolean premium) {
            this.key = key;
            this.background = background;
            this.foreground = foreground;
            this.title = title;
            this.premium = premium;
            this.sgTheme = 0;
        }
    }
}
