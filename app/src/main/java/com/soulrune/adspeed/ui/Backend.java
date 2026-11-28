package com.soulrune.adspeed.ui;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.List;

/** Framework access for the settings UI; each flavor provides FlavorBackend. */
public interface Backend {

    interface Listener {
        /** Any thread. */
        void onBackendChanged();
    }

    void init(Context app);

    void setListener(Listener l);

    void refresh();

    /** Null while not available. */
    SharedPreferences prefs();

    /** Scoped packages, or null if unknown (then all apps are shown). */
    List<String> scope();

    String status(Context ctx);

    boolean hasProblem();

    boolean canEditScope();

    void requestScope(List<String> packages);

    void removeScope(List<String> packages);

    /** Whether Settings offers the root (Vector CLI) way to change the scope. */
    boolean hasRootScopeOption();

    /** One line on the root way: what was found, or why it is unavailable. */
    String rootScopeStatus(Context ctx);
}
