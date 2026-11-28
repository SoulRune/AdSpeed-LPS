package com.soulrune.adspeed.core;

/**
 * Preference keys, as in the iOS tweak: a master switch plus "<package>-<Suffix>" keys.
 * The per-app switch defaults to on, since the framework scope already selects the apps.
 */
public final class Keys {
    private Keys() {}

    /** Preferences file / remote preference group. */
    public static final String PREFS_GROUP = "config";

    public static final String MASTER = "Enabled";            // master on/off, default true
    public static final String VERBOSE_LOG = "VerboseLog";    // log hook activity, default false

    public static final String APP_PREFIX = "enabled-";       // enabled-<package>, default true

    public static final String BLOCK_ADS = "BlockAds";            // default false
    public static final String SPEED_VIDEO = "SpeedUpVideo";      // default true
    public static final String VIDEO_RATE = "VideoRate";          // float
    public static final String COMPRESS_TIMERS = "CompressTimers";// default false
    public static final String ACCEL_CLOCK = "AccelerateClock";   // default false
    public static final String SPEED_NATIVE = "SpeedNativeVideo"; // default false
    public static final String BLOCK_STORE = "BlockStore";       // default true

    public static final boolean DEF_APP_ENABLED = true;
    public static final boolean DEF_BLOCK_ADS = false;
    public static final boolean DEF_SPEED_VIDEO = true;
    public static final float DEF_VIDEO_RATE = 5f;   // higher rates cost noticeably more CPU
    public static final boolean DEF_COMPRESS_TIMERS = false;
    public static final boolean DEF_ACCEL_CLOCK = false;
    public static final boolean DEF_SPEED_NATIVE = false;
    public static final boolean DEF_BLOCK_STORE = true;

    public static String app(String pkg, String suffix) {
        return pkg + "-" + suffix;
    }

    public static String appEnabled(String pkg) {
        return APP_PREFIX + pkg;
    }
}
