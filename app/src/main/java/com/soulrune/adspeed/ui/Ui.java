package com.soulrune.adspeed.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.TypedArray;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;

import com.soulrune.adspeed.R;
import com.soulrune.adspeed.core.Keys;

/** View helpers. */
final class Ui {
    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    static int attrColor(Context c, int attr) {
        TypedArray a = c.obtainStyledAttributes(new int[]{attr});
        try {
            return a.getColor(0, 0xff888888);
        } finally {
            a.recycle();
        }
    }

    private static TextView label(Context c, CharSequence text, int colorAttr) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setTextColor(attrColor(c, colorAttr));
        return t;
    }

    static TextView header(Context c, CharSequence text) {
        TextView t = label(c, text, android.R.attr.colorAccent);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setAllCaps(true);
        t.setPadding(dp(c, 16), dp(c, 20), dp(c, 16), dp(c, 6));
        return t;
    }

    static TextView footer(Context c, CharSequence text) {
        TextView t = label(c, text, android.R.attr.textColorSecondary);
        t.setPadding(dp(c, 16), dp(c, 2), dp(c, 16), dp(c, 8));
        return t;
    }

    static Switch switchView(Context c, int text, boolean indent) {
        Switch s = new Switch(c);
        s.setText(text);
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        int pad = dp(c, 16);
        s.setPadding(indent ? pad * 2 : pad, dp(c, 10), pad, dp(c, 10));
        return s;
    }

    static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    static void setEnabledDeep(View v, boolean enabled) {
        v.setEnabled(enabled);
        v.setAlpha(enabled ? 1f : 0.45f);
    }

    static String summary(Context c, SharedPreferences p, String pkg) {
        if (p == null) return c.getString(R.string.summary_unknown);
        if (!p.getBoolean(Keys.MASTER, true)) return c.getString(R.string.summary_master_off);
        if (!p.getBoolean(Keys.appEnabled(pkg), Keys.DEF_APP_ENABLED)) return c.getString(R.string.summary_off);
        List<String> parts = new ArrayList<>();
        if (p.getBoolean(Keys.app(pkg, Keys.BLOCK_ADS), Keys.DEF_BLOCK_ADS)) parts.add(c.getString(R.string.summary_block));
        if (p.getBoolean(Keys.app(pkg, Keys.SPEED_VIDEO), Keys.DEF_SPEED_VIDEO)) {
            parts.add("×" + formatRate(rate(p, pkg)));
            if (p.getBoolean(Keys.app(pkg, Keys.SPEED_NATIVE), Keys.DEF_SPEED_NATIVE)) parts.add(c.getString(R.string.summary_native));
        }
        if (p.getBoolean(Keys.app(pkg, Keys.COMPRESS_TIMERS), Keys.DEF_COMPRESS_TIMERS)) parts.add(c.getString(R.string.summary_timers));
        if (parts.isEmpty()) return c.getString(R.string.summary_nothing);
        return android.text.TextUtils.join(" · ", parts);
    }

    static boolean isOn(SharedPreferences p, String pkg) {
        return p != null && p.getBoolean(Keys.MASTER, true) && p.getBoolean(Keys.appEnabled(pkg), Keys.DEF_APP_ENABLED);
    }

    static float rate(SharedPreferences p, String pkg) {
        try {
            return p.getFloat(Keys.app(pkg, Keys.VIDEO_RATE), Keys.DEF_VIDEO_RATE);
        } catch (ClassCastException e) {
            return Keys.DEF_VIDEO_RATE;
        }
    }

    static String formatRate(float r) {
        return r == Math.rint(r) ? String.valueOf((int) r) : String.valueOf(r);
    }

    static final class AppEntry {
        final String pkg;
        final String label;
        final ApplicationInfo info;

        AppEntry(String pkg, String label, ApplicationInfo info) {
            this.pkg = pkg;
            this.label = label;
            this.info = info;
        }
    }

    /** Installed apps; system apps only if updated or includeSystem. */
    static List<AppEntry> installedApps(Context c, boolean includeSystem) {
        PackageManager pm = c.getPackageManager();
        List<AppEntry> out = new ArrayList<>();
        for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
            if (ai.packageName.equals(c.getPackageName())) continue;
            boolean system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                    && (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
            if (system && !includeSystem) continue;
            out.add(new AppEntry(ai.packageName, String.valueOf(ai.loadLabel(pm)), ai));
        }
        sort(out);
        return out;
    }

    static AppEntry entryFor(Context c, String pkg) {
        PackageManager pm = c.getPackageManager();
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            return new AppEntry(pkg, String.valueOf(ai.loadLabel(pm)), ai);
        } catch (PackageManager.NameNotFoundException e) {
            return new AppEntry(pkg, pkg, null);
        }
    }

    static void sort(List<AppEntry> list) {
        Collator col = Collator.getInstance();
        list.sort((a, b) -> col.compare(a.label, b.label));
    }
}
