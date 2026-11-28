package com.soulrune.adspeed.core;

import android.content.SharedPreferences;

import java.util.Collections;
import java.util.Map;

/** Per-process settings, read once at launch. */
public final class Config {
    public final boolean active;
    public final boolean verbose;
    public final boolean blockAds;
    public final boolean speedVideo;
    public final float rate;
    public final boolean compressTimers;
    public final boolean accelClock;
    public final boolean speedNative;
    public final boolean blockStore;

    private Config(boolean active, boolean verbose, boolean blockAds, boolean speedVideo, float rate,
                   boolean compressTimers, boolean accelClock, boolean speedNative, boolean blockStore) {
        this.active = active;
        this.verbose = verbose;
        this.blockAds = blockAds;
        this.speedVideo = speedVideo;
        this.rate = rate;
        this.compressTimers = compressTimers;
        this.accelClock = accelClock;
        this.speedNative = speedNative;
        this.blockStore = blockStore;
    }

    /** True if the page script is needed. */
    public boolean needsWeb() {
        return speedVideo || compressTimers || accelClock;
    }

    public static Config read(SharedPreferences prefs, String pkg) {
        Map<String, ?> all;
        try {
            all = prefs != null ? prefs.getAll() : null;
        } catch (Throwable t) {
            all = null;
        }
        if (all == null) all = Collections.emptyMap();

        boolean master = bool(all, Keys.MASTER, true);
        boolean appOn = bool(all, Keys.appEnabled(pkg), Keys.DEF_APP_ENABLED);
        float rate = number(all, Keys.app(pkg, Keys.VIDEO_RATE), Keys.DEF_VIDEO_RATE);
        if (!(rate >= 1f)) rate = 1f;          // also NaN
        if (rate > 16f) rate = 16f;            // Chromium playbackRate limit
        return new Config(
                master && appOn,
                bool(all, Keys.VERBOSE_LOG, false),
                bool(all, Keys.app(pkg, Keys.BLOCK_ADS), Keys.DEF_BLOCK_ADS),
                bool(all, Keys.app(pkg, Keys.SPEED_VIDEO), Keys.DEF_SPEED_VIDEO),
                rate,
                bool(all, Keys.app(pkg, Keys.COMPRESS_TIMERS), Keys.DEF_COMPRESS_TIMERS),
                bool(all, Keys.app(pkg, Keys.ACCEL_CLOCK), Keys.DEF_ACCEL_CLOCK),
                bool(all, Keys.app(pkg, Keys.SPEED_NATIVE), Keys.DEF_SPEED_NATIVE),
                bool(all, Keys.app(pkg, Keys.BLOCK_STORE), Keys.DEF_BLOCK_STORE));
    }

    static boolean bool(Map<String, ?> m, String key, boolean def) {
        Object v = m.get(key);
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof String) return Boolean.parseBoolean((String) v);
        if (v instanceof Number) return ((Number) v).intValue() != 0;
        return def;
    }

    static float number(Map<String, ?> m, String key, float def) {
        Object v = m.get(key);
        if (v instanceof Number) return ((Number) v).floatValue();
        if (v instanceof String) {
            try {
                return Float.parseFloat(((String) v).trim().replace(',', '.'));
            } catch (NumberFormatException ignored) {
            }
        }
        return def;
    }

    @Override
    public String toString() {
        return "active=" + active + " block=" + blockAds + " speed=" + speedVideo + " x" + rate
                + " timers=" + compressTimers + " clock=" + accelClock + " native=" + speedNative + " store=" + blockStore;
    }
}
