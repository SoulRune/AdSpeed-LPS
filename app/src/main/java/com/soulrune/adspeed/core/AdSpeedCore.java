package com.soulrune.adspeed.core;

import android.app.Activity;
import android.app.Application;
import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Ad blocking, ad-context detection, native and WebView speed-up. Settings are read once per
 * process; changes apply on the next app start.
 */
public final class AdSpeedCore {

    private static volatile AdSpeedCore instance;

    /** Called once per process for the app's own package; later calls add a class loader. */
    public static synchronized void start(String pkg, ClassLoader loader, SharedPreferences prefs, HookApi api) {
        if (instance != null) {
            instance.addLoader(loader);
            return;
        }
        Config cfg = Config.read(prefs, pkg);
        if (cfg.verbose) {
            api.log("AdSpeed in " + pkg + ": prefs " + (prefs != null ? "found" : "MISSING") + ", " + cfg);
        }
        if (!cfg.active) return;
        AdSpeedCore core = new AdSpeedCore(pkg, cfg, api);
        instance = core;
        core.init(loader);
    }

    private final String pkg;
    private final Config cfg;
    private final HookApi api;
    /** Class lookups for new loaders run here, off the main thread (hundreds of misses per loader). */
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "adspeed-hooks");
        t.setDaemon(true);
        return t;
    });
    private final String js;

    private final Set<Member> hooked = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<Member> loggedOnce = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<ClassLoader> seenLoaders = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private final Set<ClassLoader> pendingLoaders = new HashSet<>();
    private boolean drainScheduled;

    private final Set<Activity> adActivities = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    /** Ad activities between onResume and onPause, i.e. on screen. */
    private final Set<Activity> resumedAds = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    /** An ad activity is in front: set when one starts, cleared when an app activity resumes. */
    private volatile boolean adFront;
    /** Uptime when the last ad gave way to the app (store links stay blocked briefly after). */
    private volatile long adEndedAt = -1;
    /** Players started while an ad was in front; only these are re-boosted on ad resume. */
    private final Set<Object> adPlayers = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    /** Players this module sped up; set back to 1x when the ad ends (unless all video is sped up). */
    private final Map<Object, Class<?>> boosted = Collections.synchronizedMap(new WeakHashMap<>());
    /** Player -> PlaybackParameters class (null for MediaPlayer). */
    private final Map<Object, Class<?>> players = Collections.synchronizedMap(new WeakHashMap<>());
    private final Set<WebView> docStartDone = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private final Set<Class<?>> hookedClients = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final ThreadLocal<Boolean> inApply = new ThreadLocal<>();

    private AdSpeedCore(String pkg, Config cfg, HookApi api) {
        this.pkg = pkg;
        this.cfg = cfg;
        this.api = api;
        this.js = cfg.needsWeb() ? WebSpeed.script(cfg.rate, cfg.speedVideo, cfg.compressTimers, cfg.accelClock) : null;
    }

    private void log(String s) {
        if (cfg.verbose) api.log("[" + pkg + "] " + s);
    }

    // ------------------------------------------------------------------ bootstrap

    private void init(ClassLoader loader) {
        if (cfg.speedVideo || cfg.blockStore) hookAdActivities();
        if (cfg.speedVideo) hookMediaPlayer();
        if (cfg.blockStore) hookStoreBlock();
        if (js != null) hookWebView();
        if (cfg.blockAds || cfg.speedVideo) hookLoaderDiscovery();
        addLoader(loader);
        drain();
    }

    private boolean needsPerLoaderHooks() {
        return cfg.blockAds || cfg.speedVideo;
    }

    /** Batches new class loaders into one background pass. */
    private void addLoader(ClassLoader cl) {
        if (cl == null || !needsPerLoaderHooks()) return;
        synchronized (pendingLoaders) {
            if (seenLoaders.contains(cl)) return;
            pendingLoaders.add(cl);
            if (drainScheduled) return;
            drainScheduled = true;
        }
        worker.execute(this::drain);
    }

    private void drain() {
        List<ClassLoader> batch;
        synchronized (pendingLoaders) {
            drainScheduled = false;
            batch = new ArrayList<>(pendingLoaders);
            pendingLoaders.clear();
        }
        for (ClassLoader cl : batch) {
            if (!seenLoaders.add(cl)) continue;
            try {
                installFor(cl);
            } catch (Throwable t) {
                api.log("install failed for " + cl, t);
            }
        }
    }

    private void hookLoaderDiscovery() {
        try {
            Method attach = Application.class.getDeclaredMethod("attach", Context.class);
            api.hook(attach, new HookApi.Callback() {
                @Override
                public void after(HookApi.Call c) {
                    addLoader(((Application) c.thisObject).getClassLoader());
                }
            });
        } catch (Throwable t) {
            log("Application.attach not hookable: " + t);
        }
        try {
            Class<?> base = Class.forName("dalvik.system.BaseDexClassLoader");
            for (Constructor<?> ctor : base.getDeclaredConstructors()) {
                api.hook(ctor, new HookApi.Callback() {
                    @Override
                    public void after(HookApi.Call c) {
                        if (c.getThrowable() == null) addLoader((ClassLoader) c.thisObject);
                    }
                });
            }
        } catch (Throwable t) {
            log("BaseDexClassLoader not hookable: " + t);
        }
    }

    private void installFor(ClassLoader cl) {
        int n = 0;
        if (cfg.blockAds) {
            for (AdTables.Entry e : AdTables.BLOCK) {
                Class<?> c = find(cl, e.cls);
                if (c != null) n += hookStub(c, e);
            }
        }
        if (cfg.speedVideo) {
            for (String[] exo : AdTables.EXO_PLAYERS) {
                Class<?> player = find(cl, exo[0]);
                Class<?> params = find(cl, exo[1]);
                if (player != null && params != null) n += hookExo(player, params);
            }
        }
        if (n > 0) log("installed " + n + " hooks via " + cl.getClass().getSimpleName());
    }

    private static Class<?> find(ClassLoader cl, String name) {
        try {
            return Class.forName(name, false, cl);
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean isPlatformClass(Class<?> k) {
        if (k == null || k == Object.class) return true;
        String n = k.getName();
        return n.startsWith("java.") || n.startsWith("javax.") || n.startsWith("android.")
                || n.startsWith("kotlin.") || n.startsWith("dalvik.") || n.startsWith("androidx.")
                || n.startsWith("com.google.android.material.");
    }

    private boolean hookOnce(Member m, HookApi.Callback cb) {
        if (!hooked.add(m)) return false;
        api.hook(m, cb);
        return true;
    }

    // ------------------------------------------------------------------ ad blocking

    private static boolean returnTypeFits(AdTables.Stub stub, Class<?> rt) {
        switch (stub) {
            case FALSE:
            case TRUE: return rt == boolean.class || rt == Boolean.class;
            case NULL: return !rt.isPrimitive();
            default: return rt == void.class;
        }
    }

    /** Hooks every non-abstract overload of e.method in the class and its SDK superclasses. */
    private int hookStub(Class<?> cls, AdTables.Entry e) {
        int n = 0;
        for (Class<?> k = cls; !isPlatformClass(k); k = k.getSuperclass()) {
            Method[] methods;
            try {
                methods = k.getDeclaredMethods();
            } catch (Throwable t) {
                break; // missing optional dependency
            }
            for (Method m : methods) {
                if (!m.getName().equals(e.method)) continue;
                if (Modifier.isAbstract(m.getModifiers()) || m.isSynthetic()) continue;
                if (!returnTypeFits(e.stub, m.getReturnType())) continue;
                if (hookOnce(m, stubCallback(e.stub, m))) n++;
            }
        }
        return n;
    }

    private HookApi.Callback stubCallback(AdTables.Stub stub, Method m) {
        final Object value = stub == AdTables.Stub.FALSE ? Boolean.FALSE
                : stub == AdTables.Stub.TRUE ? Boolean.TRUE : null;
        final String name = m.getDeclaringClass().getName() + "." + m.getName();
        return new HookApi.Callback() {
            @Override
            public void before(HookApi.Call c) {
                c.setResult(value);
                if (stub == AdTables.Stub.VOID_HIDE && c.thisObject instanceof View) {
                    final View v = (View) c.thisObject;
                    v.post(() -> v.setVisibility(View.GONE));
                }
                if (cfg.verbose && loggedOnce.add(c.method)) log("blocked " + name);
            }
        };
    }

    // ------------------------------------------------------------------ ad context

    private static boolean isAdActivity(Activity a) {
        for (Class<?> k = a.getClass(); k != null && k != Activity.class; k = k.getSuperclass()) {
            String n = k.getName();
            for (String s : AdTables.AD_ACTIVITIES) if (s.equals(n)) return true;
            for (String p : AdTables.AD_ACTIVITY_PREFIXES) if (n.startsWith(p)) return true;
        }
        return false;
    }

    private boolean shouldSpeedNative() {
        return cfg.speedVideo && (cfg.speedNative || adFront && !adActivities.isEmpty());
    }

    /** Ad shown now or a moment ago, for the store block. */
    private boolean inAdContext() {
        if (adFront && !adActivities.isEmpty()) return true;
        long end = adEndedAt;
        return end >= 0 && SystemClock.uptimeMillis() - end < 3000;
    }

    private static boolean inAdSdk(String className) {
        for (String p : AdTables.SDK_PACKAGES) if (className.startsWith(p)) return true;
        return false;
    }

    /** The start request comes from ad SDK code (e.g. a banner or native ad click). */
    private static boolean calledFromAdSdk() {
        for (StackTraceElement f : new Throwable().getStackTrace()) {
            if (inAdSdk(f.getClassName())) return true;
        }
        return false;
    }

    /** Player registered by a start/play hook. */
    private void trackPlayer(Object player, Class<?> paramsClass) {
        players.put(player, paramsClass);
        if (adFront && !adActivities.isEmpty()) adPlayers.add(player);
    }

    private void adEnded() {
        adFront = false;
        adEndedAt = SystemClock.uptimeMillis();
        adPlayers.clear();
        if (cfg.speedNative) return;
        List<Map.Entry<Object, Class<?>>> snapshot;
        synchronized (boosted) {
            snapshot = new ArrayList<>(boosted.entrySet());
            boosted.clear();
        }
        for (Map.Entry<Object, Class<?>> en : snapshot) {
            Object p = en.getKey();
            if (p instanceof MediaPlayer) restoreMediaPlayer((MediaPlayer) p);
            else if (p != null) restoreExo(p, en.getValue());
        }
    }

    private void hookAdActivities() {
        try {
            Method onCreate = Activity.class.getDeclaredMethod("onCreate", android.os.Bundle.class);
            Method onResume = Activity.class.getDeclaredMethod("onResume");
            Method onPause = Activity.class.getDeclaredMethod("onPause");
            Method onDestroy = Activity.class.getDeclaredMethod("onDestroy");
            hookOnce(onCreate, new HookApi.Callback() {
                @Override
                public void before(HookApi.Call c) {
                    Activity a = (Activity) c.thisObject;
                    if (isAdActivity(a)) {
                        adFront = true;
                        if (adActivities.add(a)) {
                            log("ad activity: " + a.getClass().getName() + " depth=" + adActivities.size());
                        }
                    }
                }
            });
            hookOnce(onResume, new HookApi.Callback() {
                @Override
                public void after(HookApi.Call c) {
                    Activity a = (Activity) c.thisObject;
                    if (!adActivities.contains(a)) {
                        // The app is back (SDK helper activities don't count).
                        if (adFront && !inAdSdk(a.getClass().getName())) {
                            adEnded();
                            log("ad ended: " + a.getClass().getName());
                        }
                        return;
                    }
                    adFront = true;
                    resumedAds.add(a);
                    reapplyToPlayers();
                    if (js != null) {
                        View root = a.getWindow() != null ? a.getWindow().getDecorView() : null;
                        if (root != null) {
                            root.postDelayed(() -> injectTree(root), 500);
                            root.postDelayed(() -> injectTree(root), 2000);
                        }
                    }
                }
            });
            hookOnce(onPause, new HookApi.Callback() {
                @Override
                public void after(HookApi.Call c) {
                    resumedAds.remove((Activity) c.thisObject);
                }
            });
            hookOnce(onDestroy, new HookApi.Callback() {
                @Override
                public void after(HookApi.Call c) {
                    adActivities.remove((Activity) c.thisObject);
                    resumedAds.remove((Activity) c.thisObject);
                }
            });
        } catch (Throwable t) {
            api.log("activity hooks failed", t);
        }
    }

    private void reapplyToPlayers() {
        List<Map.Entry<Object, Class<?>>> snapshot;
        synchronized (players) {
            snapshot = new ArrayList<>(players.entrySet());
        }
        for (Map.Entry<Object, Class<?>> en : snapshot) {
            Object p = en.getKey();
            if (!cfg.speedNative && !adPlayers.contains(p)) continue;  // e.g. the game's music
            if (p instanceof MediaPlayer) {
                try {
                    if (((MediaPlayer) p).isPlaying()) applyMediaPlayer((MediaPlayer) p);
                } catch (Throwable ignored) {
                }
            } else if (p != null) {
                applyExo(p, en.getValue());
            }
        }
    }

    // ------------------------------------------------------------------ store block

    private static final Set<String> STORE_SCHEMES = new HashSet<>(Arrays.asList(
            "market", "samsungapps", "appmarket", "amzn", "mimarket", "hiapplink"));
    private static final Set<String> STORE_PACKAGES = new HashSet<>(Arrays.asList(
            "com.android.vending", "com.google.android.finsky", "com.sec.android.app.samsungapps",
            "com.huawei.appmarket", "com.xiaomi.market", "com.xiaomi.mipicks", "com.amazon.venezia",
            "com.heytap.market", "com.oppo.market", "com.bbk.appstore", "ru.vk.store"));
    private static final Set<String> STORE_HOSTS = new HashSet<>(Arrays.asList(
            "galaxystore.samsung.com", "appgallery.huawei.com"));
    private static final Set<String> START_METHODS = new HashSet<>(Arrays.asList(
            "execStartActivity", "execStartActivities", "execStartActivitiesAsUser", "execStartActivityAsCaller"));

    /**
     * Every activity start from the app goes through Instrumentation.execStartActivity*
     * (Activity, Context, Fragment, Custom Tabs). Blocked: store links opened by an ad (ad on
     * screen, closed under 3 s ago, or ad SDK code in the call stack), and while an ad is on
     * screen anything that leaves the app. The app's own store links (rate, update) still work.
     */
    private void hookStoreBlock() {
        int n = 0;
        for (Method m : Instrumentation.class.getDeclaredMethods()) {
            Class<?> rt = m.getReturnType();
            if (!START_METHODS.contains(m.getName()) || (rt.isPrimitive() && rt != int.class && rt != void.class)) continue;
            Object skipped = rt == int.class ? (Object) 0 : null;  // START_SUCCESS / no result
            hookOnce(m, new HookApi.Callback() {
                @Override
                public void before(HookApi.Call c) {
                    for (Object a : c.args) {
                        Intent[] intents = a instanceof Intent ? new Intent[]{(Intent) a}
                                : a instanceof Intent[] ? (Intent[]) a : null;
                        if (intents == null) continue;
                        for (Intent i : intents) {
                            if (i != null && shouldBlock((Instrumentation) c.thisObject, i)) {
                                c.setResult(skipped);
                                return;
                            }
                        }
                    }
                }
            });
            n++;
        }
        log("store block: " + n + " hooks");
    }

    private static String targetOf(Intent i) {
        return i.getComponent() != null ? i.getComponent().getPackageName() : i.getPackage();
    }

    private boolean shouldBlock(Instrumentation inst, Intent i) {
        String target = targetOf(i);
        if (pkg.equals(target)) return false;          // the app's own (and its SDKs') activities
        boolean store = isStoreIntent(i) && (inAdContext() || calledFromAdSdk());
        if (!store && (resumedAds.isEmpty() || resolvesToApp(inst, i))) return false;
        log("blocked " + (store ? "store" : "link during ad") + ": " + i);
        return true;
    }

    /** An implicit intent may still open one of the app's own activities. */
    private boolean resolvesToApp(Instrumentation inst, Intent i) {
        if (targetOf(i) != null) return false;
        try {
            ComponentName cn = i.resolveActivity(inst.getTargetContext().getPackageManager());
            return cn != null && pkg.equals(cn.getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean isStoreIntent(Intent i) {
        String target = targetOf(i);
        if (target != null && STORE_PACKAGES.contains(target)) return true;
        Uri u = i.getData();
        if (u == null) {
            Object inner = Intent.ACTION_CHOOSER.equals(i.getAction()) ? i.getParcelableExtra(Intent.EXTRA_INTENT) : null;
            return inner instanceof Intent && isStoreIntent((Intent) inner);
        }
        String scheme = lower(u.getScheme());
        if (STORE_SCHEMES.contains(scheme)) return true;
        if (scheme.equals("intent")) {
            try {
                return isStoreIntent(Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME));
            } catch (Throwable t) {
                return false;
            }
        }
        String host = lower(u.getHost());
        String path = u.getPath() != null ? u.getPath() : "";
        return host.equals("play.google.com") || host.equals("market.android.com")
                ? path.startsWith("/store")
                : STORE_HOSTS.contains(host) || host.equals("www.amazon.com") && path.startsWith("/gp/mas/");
    }

    private static String lower(String s) {
        return s != null ? s.toLowerCase(Locale.ROOT) : "";
    }

    // ------------------------------------------------------------------ native video

    /** Fallback rates: some MediaPlayer builds reject high speeds. */
    private float[] rateLadder() {
        float r = cfg.rate;
        return new float[]{r, Math.min(r, 4f), Math.min(r, 2f)};
    }

    private void hookMediaPlayer() {
        try {
            hookOnce(MediaPlayer.class.getDeclaredMethod("start"), new HookApi.Callback() {
                @Override
                public void after(HookApi.Call c) {
                    MediaPlayer mp = (MediaPlayer) c.thisObject;
                    trackPlayer(mp, null);
                    if (c.getThrowable() == null && shouldSpeedNative()) applyMediaPlayer(mp);
                }
            });
            // Push the speed back up if the SDK lowers it.
            hookOnce(MediaPlayer.class.getDeclaredMethod("setPlaybackParams", PlaybackParams.class), new HookApi.Callback() {
                @Override
                public void after(HookApi.Call c) {
                    if (inApply.get() != null || c.getThrowable() != null || !shouldSpeedNative()) return;
                    PlaybackParams p = (PlaybackParams) c.args[0];
                    float s;
                    try {
                        s = p.getSpeed();
                    } catch (Throwable t) {
                        return;
                    }
                    if (s > 0f && s < cfg.rate) applyMediaPlayer((MediaPlayer) c.thisObject);
                }
            });
        } catch (Throwable t) {
            api.log("MediaPlayer hooks failed", t);
        }
    }

    private void applyMediaPlayer(MediaPlayer mp) {
        inApply.set(Boolean.TRUE);
        try {
            for (float r : rateLadder()) {
                try {
                    PlaybackParams p = mp.getPlaybackParams();
                    float cur = 1f;
                    try {
                        cur = p.getSpeed();
                    } catch (Throwable ignored) {
                    }
                    if (cur >= r) return;
                    mp.setPlaybackParams(p.setSpeed(r));
                    boosted.put(mp, null);
                    log("MediaPlayer x" + r);
                    return;
                } catch (IllegalStateException notReady) {
                    return;
                } catch (Throwable rejected) {
                    // try a lower rate
                }
            }
        } finally {
            inApply.remove();
        }
    }

    private int hookExo(Class<?> player, Class<?> paramsClass) {
        int n = 0;
        try {
            Method setParams = player.getDeclaredMethod("setPlaybackParameters", paramsClass);
            if (hookOnce(setParams, new HookApi.Callback() {
                @Override
                public void before(HookApi.Call c) {
                    if (!shouldSpeedNative() || c.args[0] == null) return;
                    float s = floatField(c.args[0], "speed", 1f);
                    if (s > 0f && s < cfg.rate) {
                        Object bumped = newParams(paramsClass, cfg.rate, floatField(c.args[0], "pitch", 1f));
                        if (bumped != null) c.args[0] = bumped;
                    }
                }
            })) n++;
        } catch (Throwable ignored) {
        }
        try {
            Method setPwr = player.getDeclaredMethod("setPlayWhenReady", boolean.class);
            if (hookOnce(setPwr, new HookApi.Callback() {
                @Override
                public void after(HookApi.Call c) {
                    trackPlayer(c.thisObject, paramsClass);
                    if (Boolean.TRUE.equals(c.args[0]) && shouldSpeedNative()) applyExo(c.thisObject, paramsClass);
                }
            })) n++;
        } catch (Throwable ignored) {
        }
        return n;
    }

    /** ExoPlayer must be driven from its application looper. */
    private void applyExo(Object player, Class<?> paramsClass) {
        try {
            // ExoPlayerImpl is package-private.
            Method getLooper = player.getClass().getMethod("getApplicationLooper");
            getLooper.setAccessible(true);
            Looper looper = (Looper) getLooper.invoke(player);
            Runnable r = () -> {
                try {
                    Method get = player.getClass().getMethod("getPlaybackParameters");
                    get.setAccessible(true);
                    Object cur = get.invoke(player);
                    if (cur != null && floatField(cur, "speed", 1f) >= cfg.rate) return;
                    Object p = newParams(paramsClass, cfg.rate, 1f);
                    if (p == null) return;
                    Method set = player.getClass().getMethod("setPlaybackParameters", paramsClass);
                    set.setAccessible(true);
                    set.invoke(player, p);
                    boosted.put(player, paramsClass);
                    log("ExoPlayer x" + cfg.rate);
                } catch (Throwable t) {
                    log("ExoPlayer speed failed: " + t);
                }
            };
            if (looper == null || looper == Looper.myLooper()) r.run();
            else new Handler(looper).post(r);
        } catch (Throwable t) {
            log("ExoPlayer looper lookup failed: " + t);
        }
    }

    /** Only while playing: a speed change on a paused MediaPlayer starts it. */
    private void restoreMediaPlayer(MediaPlayer mp) {
        inApply.set(Boolean.TRUE);
        try {
            if (!mp.isPlaying()) return;
            PlaybackParams p = mp.getPlaybackParams();
            if (p.getSpeed() > 1f) mp.setPlaybackParams(p.setSpeed(1f));
        } catch (Throwable ignored) {
            // released or not prepared
        } finally {
            inApply.remove();
        }
    }

    private void restoreExo(Object player, Class<?> paramsClass) {
        try {
            Method getLooper = player.getClass().getMethod("getApplicationLooper");
            getLooper.setAccessible(true);
            Looper looper = (Looper) getLooper.invoke(player);
            Runnable r = () -> {
                try {
                    Method get = player.getClass().getMethod("getPlaybackParameters");
                    get.setAccessible(true);
                    Object cur = get.invoke(player);
                    if (cur == null || floatField(cur, "speed", 1f) < cfg.rate) return;  // changed since
                    Object p = newParams(paramsClass, 1f, 1f);
                    if (p == null) return;
                    Method set = player.getClass().getMethod("setPlaybackParameters", paramsClass);
                    set.setAccessible(true);
                    set.invoke(player, p);
                } catch (Throwable ignored) {
                    // released
                }
            };
            if (looper == null || looper == Looper.myLooper()) r.run();
            else new Handler(looper).post(r);
        } catch (Throwable ignored) {
        }
    }

    private static float floatField(Object o, String name, float def) {
        try {
            Field f = o.getClass().getField(name);
            return f.getFloat(o);
        } catch (Throwable t) {
            return def;
        }
    }

    private static Object newParams(Class<?> paramsClass, float speed, float pitch) {
        try {
            return paramsClass.getConstructor(float.class, float.class).newInstance(speed, pitch);
        } catch (Throwable t) {
            try {
                return paramsClass.getConstructor(float.class).newInstance(speed);
            } catch (Throwable t2) {
                return null;
            }
        }
    }

    // ------------------------------------------------------------------ WebView

    private void hookWebView() {
        // 1) Document-start script on every new WebView.
        for (Constructor<?> ctor : WebView.class.getDeclaredConstructors()) {
            hookOnce(ctor, new HookApi.Callback() {
                @Override
                public void after(HookApi.Call c) {
                    if (c.getThrowable() == null) addDocumentStart((WebView) c.thisObject);
                }
            });
        }
        // 2) Page callbacks of the base and every concrete WebViewClient.
        hookClientClass(WebViewClient.class);
        try {
            hookOnce(WebView.class.getDeclaredMethod("setWebViewClient", WebViewClient.class), new HookApi.Callback() {
                @Override
                public void after(HookApi.Call c) {
                    Object client = c.args[0];
                    if (client != null) hookClientClass(client.getClass());
                }
            });
        } catch (Throwable t) {
            log("setWebViewClient not hookable: " + t);
        }
        // 3) Delayed injection after each load call.
        for (Method m : WebView.class.getDeclaredMethods()) {
            String n = m.getName();
            if (!Modifier.isPublic(m.getModifiers())) continue;
            if (!(n.equals("loadUrl") || n.equals("loadData") || n.equals("loadDataWithBaseURL") || n.equals("postUrl"))) continue;
            hookOnce(m, new HookApi.Callback() {
                @Override
                public void after(HookApi.Call c) {
                    final WebView w = (WebView) c.thisObject;
                    w.postDelayed(() -> inject(w), 400);
                    w.postDelayed(() -> inject(w), 1500);
                    w.postDelayed(() -> inject(w), 4000);
                }
            });
        }
    }

    private void hookClientClass(Class<?> cls) {
        if (!hookedClients.add(cls)) return;
        for (Class<?> k = cls; k != null && k != Object.class; k = k.getSuperclass()) {
            for (Method m : safeDeclaredMethods(k)) {
                String n = m.getName();
                if (!(n.equals("onPageStarted") || n.equals("onPageFinished"))) continue;
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length < 2 || pt[0] != WebView.class || Modifier.isAbstract(m.getModifiers())) continue;
                hookOnce(m, new HookApi.Callback() {
                    @Override
                    public void after(HookApi.Call c) {
                        if (c.args[0] instanceof WebView) inject((WebView) c.args[0]);
                    }
                });
            }
            if (k == WebViewClient.class) break;
        }
    }

    private static Method[] safeDeclaredMethods(Class<?> k) {
        try {
            return k.getDeclaredMethods();
        } catch (Throwable t) {
            return new Method[0];
        }
    }

    private void addDocumentStart(WebView w) {
        if (!docStartDone.add(w)) return; // constructors chain
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addDocumentStartJavaScript(w, js, Collections.singleton("*"));
                log("WebView created -> document-start script");
                return;
            }
        } catch (Throwable t) {
            log("document-start script unavailable: " + t);
        }
        log("WebView created -> page-event injection");
    }

    private void inject(WebView w) {
        try {
            w.evaluateJavascript(js, null);
        } catch (Throwable ignored) {
            // destroyed WebView; the next page event retries
        }
    }

    private void injectTree(View v) {
        if (v instanceof WebView) {
            inject((WebView) v);
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) injectTree(g.getChildAt(i));
        }
    }
}
