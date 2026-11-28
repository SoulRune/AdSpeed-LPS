package com.soulrune.adspeed.flavor;

import java.lang.reflect.Member;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import com.soulrune.adspeed.BuildConfig;
import com.soulrune.adspeed.core.AdSpeedCore;
import com.soulrune.adspeed.core.HookApi;
import com.soulrune.adspeed.core.Keys;

/** Classic Xposed API entry (assets/xposed_init). */
public class UniversalEntry implements IXposedHookLoadPackage {

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if (!lp.isFirstApplication) return;
        if (BuildConfig.APPLICATION_ID.equals(lp.packageName)) return;
        XSharedPreferences prefs = new XSharedPreferences(BuildConfig.APPLICATION_ID, Keys.PREFS_GROUP);
        AdSpeedCore.start(lp.packageName, lp.classLoader, prefs, new Api());
    }

    static final class Api implements HookApi {
        private static final String KEY = "adspeed.call";

        @Override
        public void hook(Member member, Callback cb) {
            try {
                XposedBridge.hookMethod(member, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        // param.args is shared, so argument changes stick.
                        Call c = new Call(param.method, param.thisObject, param.args);
                        param.setObjectExtra(KEY, c);
                        try {
                            cb.before(c);
                        } catch (Throwable t) {
                            log("before() failed in " + member, t);
                            return;
                        }
                        if (c.isReturnEarly()) param.setResult(c.getResult());
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object o = param.getObjectExtra(KEY);
                        Call c = o instanceof Call ? (Call) o : new Call(param.method, param.thisObject, param.args);
                        c.setOriginalOutcome(param.getResult(), param.getThrowable());
                        try {
                            cb.after(c);
                        } catch (Throwable t) {
                            log("after() failed in " + member, t);
                            return;
                        }
                        if (c.isReturnEarly()) param.setResult(c.getResult());
                    }
                });
            } catch (Throwable t) {
                log("hook failed: " + member, t);
            }
        }

        @Override
        public void log(String message) {
            XposedBridge.log("AdSpeed: " + message);
        }

        @Override
        public void log(String message, Throwable t) {
            XposedBridge.log("AdSpeed: " + message + ": " + t);
        }
    }
}
