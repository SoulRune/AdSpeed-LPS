package com.soulrune.adspeed.ui;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.soulrune.adspeed.R;
import com.soulrune.adspeed.core.Keys;

/** Per-app settings. Rows are disabled while the app is off; speed-up rows also while blocking. */
public final class AppActivity extends Activity implements Backend.Listener {
    static final String EXTRA_PKG = "pkg";
    static final String EXTRA_IN_SCOPE = "inScope";

    private String pkg;
    private boolean inScope;
    private Backend backend;
    private LinearLayout content;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(UiSettings.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        backend = App.backend();
        pkg = getIntent().getStringExtra(EXTRA_PKG);
        inScope = getIntent().getBooleanExtra(EXTRA_IN_SCOPE, false);
        if (pkg == null) {
            finish();
            return;
        }
        Ui.AppEntry entry = Ui.entryFor(this, pkg);
        setTitle(entry.label);
        if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true);

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, Ui.dp(this, 24));
        scroll.addView(content);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        backend.setListener(this);
        build();
    }

    @Override
    protected void onPause() {
        super.onPause();
        backend.setListener(null);
    }

    @Override
    public void onBackendChanged() {
        runOnUiThread(this::build);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /** Adds the app to the module scope or takes it out (framework service or Vector CLI). */
    private void addScopeButton(boolean scoped) {
        Button b = new Button(this);
        b.setText(scoped ? R.string.scope_button_remove : R.string.scope_button_add);
        b.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                .setTitle(getTitle())
                .setMessage(scoped ? R.string.scope_remove_q : R.string.scope_add_q)
                .setPositiveButton(scoped ? R.string.scope_remove : R.string.scope_add, (d, w) -> {
                    java.util.List<String> one = java.util.Collections.singletonList(pkg);
                    if (scoped) backend.removeScope(one);
                    else backend.requestScope(one);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show());
        LinearLayout.LayoutParams lp = Ui.matchWrap();
        int m = Ui.dp(this, 16);
        lp.setMargins(m, Ui.dp(this, 8), m, Ui.dp(this, 4));
        content.addView(b, lp);
    }

    private String k(String suffix) {
        return Keys.app(pkg, suffix);
    }

    private void build() {
        content.removeAllViews();
        SharedPreferences p = backend.prefs();

        TextView pk = Ui.footer(this, pkg);
        pk.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), 0);
        content.addView(pk);

        if (p == null) {
            content.addView(Ui.footer(this, backend.status(this)));
            return;
        }
        java.util.List<String> scope = backend.scope();
        boolean scoped = scope != null ? scope.contains(pkg) : inScope;
        if (scope != null && !scoped) {
            content.addView(Ui.footer(this, getString(backend.canEditScope()
                    ? R.string.app_not_in_scope_modern : R.string.app_not_in_scope)));
        }
        if (backend.canEditScope()) addScopeButton(scoped);

        String enableKey = Keys.appEnabled(pkg);
        boolean enabled = p.getBoolean(enableKey, Keys.DEF_APP_ENABLED);
        boolean blocked = p.getBoolean(k(Keys.BLOCK_ADS), Keys.DEF_BLOCK_ADS);
        boolean speedOn = p.getBoolean(k(Keys.SPEED_VIDEO), Keys.DEF_SPEED_VIDEO);
        boolean timersOn = p.getBoolean(k(Keys.COMPRESS_TIMERS), Keys.DEF_COMPRESS_TIMERS);
        boolean speedOff = !enabled || blocked;

        content.addView(Ui.footer(this, getString(R.string.app_footer)));
        addSwitch(p, R.string.app_enabled, enableKey, Keys.DEF_APP_ENABLED, true, false, true);
        addSwitch(p, R.string.block_ads, k(Keys.BLOCK_ADS), Keys.DEF_BLOCK_ADS, enabled, false, true);
        content.addView(Ui.footer(this, getString(R.string.block_ads_footer)));
        addSwitch(p, R.string.block_store, k(Keys.BLOCK_STORE), Keys.DEF_BLOCK_STORE, enabled, false, false);
        content.addView(Ui.footer(this, getString(R.string.block_store_footer)));

        content.addView(Ui.header(this, getString(R.string.group_fast_forward)));
        addSwitch(p, R.string.fast_forward, k(Keys.SPEED_VIDEO), Keys.DEF_SPEED_VIDEO, !speedOff, false, true);
        if (speedOn) {
            addSwitch(p, R.string.include_native, k(Keys.SPEED_NATIVE), Keys.DEF_SPEED_NATIVE, !speedOff, true, false);
        }
        content.addView(Ui.footer(this, getString(!enabled ? R.string.footer_enable_first
                : blocked ? R.string.footer_blocked : R.string.footer_fast_forward)));

        content.addView(Ui.header(this, getString(R.string.group_countdowns)));
        addSwitch(p, R.string.rush_countdowns, k(Keys.COMPRESS_TIMERS), Keys.DEF_COMPRESS_TIMERS, !speedOff, false, true);
        if (timersOn) {
            addSwitch(p, R.string.accelerate_clock, k(Keys.ACCEL_CLOCK), Keys.DEF_ACCEL_CLOCK, !speedOff, true, false);
        }
        content.addView(Ui.footer(this, getString(R.string.footer_countdowns)));

        content.addView(Ui.header(this, getString(R.string.group_speed)));
        addRateField(p, !speedOff);
        content.addView(Ui.footer(this, getString(R.string.footer_speed)));

        Button info = new Button(this);
        info.setText(R.string.open_app_info);
        info.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)));
            } catch (Throwable ignored) {
            }
        });
        LinearLayout.LayoutParams blp = Ui.matchWrap();
        blp.setMargins(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), 0);
        content.addView(info, blp);
        content.addView(Ui.footer(this, getString(R.string.restart_hint)));
    }

    /** rebuild: redraw the page when this switch changes. */
    private void addSwitch(SharedPreferences p, int text, String key, boolean def, boolean enabled,
                           boolean indent, boolean rebuild) {
        Switch s = Ui.switchView(this, text, indent);
        s.setChecked(p.getBoolean(key, def));
        Ui.setEnabledDeep(s, enabled);
        s.setOnCheckedChangeListener((b, on) -> {
            p.edit().putBoolean(key, on).apply();
            if (rebuild) content.post(this::build);
        });
        content.addView(s, Ui.matchWrap());
    }

    private void addRateField(SharedPreferences p, boolean enabled) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Ui.dp(this, 16);
        row.setPadding(pad, 0, pad, 0);
        TextView label = new TextView(this);
        label.setText(R.string.multiplier);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        row.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        EditText field = new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        field.setText(Ui.formatRate(Ui.rate(p, pkg)));
        field.setMinWidth(Ui.dp(this, 80));
        field.setGravity(Gravity.END);
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override
            public void afterTextChanged(Editable s) {
                try {
                    float v = Float.parseFloat(s.toString().trim().replace(',', '.'));
                    if (v >= 1f && v <= 16f) p.edit().putFloat(k(Keys.VIDEO_RATE), v).apply();
                } catch (NumberFormatException ignored) {
                }
            }
        });
        row.addView(field);
        Ui.setEnabledDeep(row, enabled);
        field.setEnabled(enabled);
        content.addView(row, Ui.matchWrap());
    }
}
