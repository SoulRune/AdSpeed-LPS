package com.soulrune.adspeed.flavor;

import android.content.SharedPreferences;
import android.util.Log;

import java.lang.reflect.Executable;
import java.lang.reflect.Member;

import com.soulrune.adspeed.BuildConfig;
import com.soulrune.adspeed.core.AdSpeedCore;
import com.soulrune.adspeed.core.HookApi;
import com.soulrune.adspeed.core.Keys;
import io.github.libxposed.api.XposedModule;

/** libxposed API 101 entry (META-INF/xposed/java_init.list). */
public class ModernEntry extends XposedModule {
    private static final String TAG = "AdSpeed";

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!param.isFirstPackage()) return;
        String pkg = param.getPackageName();
        if (BuildConfig.APPLICATION_ID.equals(pkg)) return;
        SharedPreferences prefs = null;
        try {
            prefs = getRemotePreferences(Keys.PREFS_GROUP);
        } catch (Throwable t) {
            log(Log.WARN, TAG, "remote preferences unavailable, using defaults", t);
        }
        AdSpeedCore.start(pkg, param.getClassLoader(), prefs, new Api());
    }

    final class Api implements HookApi {
        @Override
        public void hook(Member member, Callback cb) {
            try {
                ModernEntry.this.hook((Executable) member).intercept(chain -> {
                    Object[] args = chain.getArgs().toArray();
                    Call c = new Call(member, chain.getThisObject(), args);
                    try {
                        cb.before(c);
                    } catch (Throwable t) {
                        log("before() failed in " + member, t);
                    }
                    if (c.isReturnEarly()) return c.getResult();

                    Object result = null;
                    Throwable thrown = null;
                    try {
                        result = chain.proceed(args); // with changed arguments
                    } catch (Throwable t) {
                        thrown = t;
                    }
                    c.setOriginalOutcome(result, thrown);
                    try {
                        cb.after(c);
                    } catch (Throwable t) {
                        log("after() failed in " + member, t);
                    }
                    if (c.isReturnEarly()) return c.getResult();
                    if (thrown != null) throw thrown;
                    return result;
                });
            } catch (Throwable t) {
                log("hook failed: " + member, t);
            }
        }

        @Override
        public void log(String message) {
            ModernEntry.this.log(Log.INFO, TAG, message);
        }

        @Override
        public void log(String message, Throwable t) {
            ModernEntry.this.log(Log.WARN, TAG, message, t);
        }
    }
}
