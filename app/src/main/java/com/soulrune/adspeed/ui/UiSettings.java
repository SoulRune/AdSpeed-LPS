package com.soulrune.adspeed.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import java.util.Locale;

/**
 * Settings of the module's own UI, kept in a private file: they never reach the hooked apps.
 */
public final class UiSettings {
    private static final String FILE = "ui";
    private static final String KEY_LANGUAGE = "language";     // "" = system, or a language tag
    private static final String KEY_ROOT_SCOPE = "rootScope";  // change the scope through root

    /** Language tags offered in Settings, after "system". */
    static final String[] LANGUAGES = {"en", "ru"};

    private UiSettings() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static String language(Context c) {
        return prefs(c).getString(KEY_LANGUAGE, "");
    }

    static void setLanguage(Context c, String tag) {
        prefs(c).edit().putString(KEY_LANGUAGE, tag == null ? "" : tag).apply();
    }

    public static boolean rootScope(Context c) {
        return prefs(c).getBoolean(KEY_ROOT_SCOPE, true);
    }

    static void setRootScope(Context c, boolean on) {
        prefs(c).edit().putBoolean(KEY_ROOT_SCOPE, on).apply();
    }

    /** Base context with the chosen language; for Activity.attachBaseContext. */
    static Context wrap(Context base) {
        // getApplicationContext() is still null this early, so read the file from base.
        String tag = base.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_LANGUAGE, "");
        if (tag.isEmpty()) return base;
        Configuration conf = new Configuration(base.getResources().getConfiguration());
        conf.setLocale(Locale.forLanguageTag(tag));
        return base.createConfigurationContext(conf);
    }
}
