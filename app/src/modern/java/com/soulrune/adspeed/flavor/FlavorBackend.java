package com.soulrune.adspeed.flavor;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

import com.soulrune.adspeed.BuildConfig;
import com.soulrune.adspeed.R;
import com.soulrune.adspeed.core.Keys;
import com.soulrune.adspeed.ui.Backend;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

/** libxposed XposedService: scope, scope requests and remote preferences. */
public final class FlavorBackend implements Backend, XposedServiceHelper.OnServiceListener {

    private volatile XposedService service;
    private volatile SharedPreferences prefs;
    private volatile List<String> scope;
    private volatile String error;
    private volatile Listener listener;

    @Override
    public void init(Context app) {
        XposedServiceHelper.registerListener(this);
    }

    @Override
    public void setListener(Listener l) {
        listener = l;
    }

    private void changed() {
        Listener l = listener;
        if (l != null) l.onBackendChanged();
    }

    @Override
    public void onServiceBind(XposedService s) {
        service = s;
        try {
            prefs = s.getRemotePreferences(Keys.PREFS_GROUP);
            error = null;
        } catch (Throwable t) {
            prefs = null;
            error = t.getMessage();
        }
        readScope();
        changed();
    }

    @Override
    public void onServiceDied(XposedService s) {
        service = null;
        prefs = null;
        scope = null;
        changed();
    }

    private void readScope() {
        XposedService s = service;
        if (s == null) return;
        try {
            List<String> list = new ArrayList<>(s.getScope());
            list.remove(BuildConfig.APPLICATION_ID);
            list.remove("system");
            list.remove("android");
            scope = list;
        } catch (Throwable t) {
            error = t.getMessage();
        }
    }

    @Override
    public void refresh() {
        new Thread(() -> {
            readScope();
            changed();
        }, "adspeed-scope").start();
    }

    @Override
    public SharedPreferences prefs() {
        return prefs;
    }

    @Override
    public List<String> scope() {
        return scope;
    }

    @Override
    public String status(Context ctx) {
        XposedService s = service;
        if (s == null) return ctx.getString(R.string.status_modern_waiting);
        String fw;
        try {
            fw = s.getFrameworkName() + " " + s.getFrameworkVersion() + " (API " + s.getApiVersion() + ")";
        } catch (Throwable t) {
            fw = "Xposed";
        }
        if (prefs == null) return ctx.getString(R.string.status_modern_no_prefs, fw, String.valueOf(error));
        return ctx.getString(R.string.status_modern_ok, fw);
    }

    @Override
    public boolean hasProblem() {
        return service == null || prefs == null;
    }

    @Override
    public boolean canEditScope() {
        return service != null;
    }

    @Override
    public void requestScope(List<String> packages) {
        XposedService s = service;
        if (s == null || packages.isEmpty()) return;
        try {
            s.requestScope(packages, new XposedService.OnScopeEventListener() {
                @Override
                public void onScopeRequestApproved(List<String> approved) {
                    refresh();
                }

                @Override
                public void onScopeRequestFailed(String message) {
                    error = message;
                    refresh();
                }
            });
        } catch (Throwable t) {
            error = t.getMessage();
            changed();
        }
    }

    @Override
    public boolean hasRootScopeOption() {
        return false;  // the framework service changes the scope, no root needed
    }

    @Override
    public String rootScopeStatus(Context ctx) {
        return "";
    }

    @Override
    public void removeScope(List<String> packages) {
        XposedService s = service;
        if (s == null || packages.isEmpty()) return;
        new Thread(() -> {
            try {
                s.removeScope(packages);
            } catch (Throwable t) {
                error = t.getMessage();
            }
            readScope();
            changed();
        }, "adspeed-scope").start();
    }
}
