package com.soulrune.adspeed.ui;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.Locale;

import com.soulrune.adspeed.BuildConfig;
import com.soulrune.adspeed.R;

/** Settings of the module app itself: root scope changes, language, version. */
public final class SettingsActivity extends Activity implements Backend.Listener {
    private Backend backend;
    private LinearLayout content;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(UiSettings.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        backend = App.backend();
        setTitle(R.string.settings_title);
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

    private void build() {
        content.removeAllViews();

        if (backend.hasRootScopeOption()) {
            content.addView(Ui.header(this, getString(R.string.settings_scope)));
            Switch root = Ui.switchView(this, R.string.settings_root_scope, false);
            root.setChecked(UiSettings.rootScope(this));
            root.setOnCheckedChangeListener((b, on) -> {
                UiSettings.setRootScope(this, on);
                backend.refresh();
            });
            content.addView(root);
            content.addView(Ui.footer(this, getString(R.string.settings_root_scope_footer)
                    + "\n\n" + backend.rootScopeStatus(this)));
        }

        content.addView(Ui.header(this, getString(R.string.settings_language)));
        RadioGroup group = new RadioGroup(this);
        int pad = Ui.dp(this, 16);
        group.setPadding(pad, 0, pad, 0);
        String current = UiSettings.language(this);
        addLanguage(group, "", getString(R.string.settings_language_system), current);
        for (String tag : UiSettings.LANGUAGES) {
            Locale l = Locale.forLanguageTag(tag);
            String name = l.getDisplayLanguage(l);
            name = name.isEmpty() ? tag : name.substring(0, 1).toUpperCase(l) + name.substring(1);
            addLanguage(group, tag, name, current);
        }
        content.addView(group, Ui.matchWrap());

        TextView version = Ui.footer(this, getString(R.string.settings_version,
                BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE));
        version.setPadding(pad, Ui.dp(this, 32), pad, 0);
        content.addView(version);
    }

    private void addLanguage(RadioGroup group, String tag, String label, String current) {
        RadioButton b = new RadioButton(this);
        b.setText(label);
        b.setTextSize(16);
        int v = Ui.dp(this, 8);
        b.setPadding(b.getPaddingLeft(), v, b.getPaddingRight(), v);
        group.addView(b);
        b.setChecked(tag.equals(current));
        b.setOnCheckedChangeListener((btn, on) -> {
            if (!on || tag.equals(UiSettings.language(this))) return;
            UiSettings.setLanguage(this, tag);
            recreate();
        });
    }
}
