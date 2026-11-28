package com.soulrune.adspeed.ui;

import android.app.Application;

import com.soulrune.adspeed.flavor.FlavorBackend;

public final class App extends Application {
    private static final Backend BACKEND = new FlavorBackend();

    public static Backend backend() {
        return BACKEND;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        BACKEND.init(this);
    }
}
