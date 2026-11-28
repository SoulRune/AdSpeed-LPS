package com.soulrune.adspeed.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.soulrune.adspeed.R;
import com.soulrune.adspeed.core.Keys;

/** Master switch and the list of scoped apps. */
public final class MainActivity extends Activity implements Backend.Listener {

    private boolean loadingApps;

    private static final int GREEN = 0xff2e9e4f;

    private Backend backend;
    private TextView status;
    private Switch master;
    private Switch verbose;
    private EditText search;
    private final Adapter adapter = new Adapter();

    private List<Ui.AppEntry> allApps;          // loaded lazily
    private boolean showAll;
    private final Map<String, Drawable> icons = new HashMap<>();

    /** Language this activity was created with; it is recreated when Settings changes it. */
    private String language;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(UiSettings.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        language = UiSettings.language(this);
        backend = App.backend();
        setTitle(R.string.app_name);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        status = new TextView(this);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        int p = Ui.dp(this, 12);
        status.setPadding(p, p, p, p);
        LinearLayout.LayoutParams slp = Ui.matchWrap();
        slp.setMargins(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 4));
        root.addView(status, slp);

        master = Ui.switchView(this, R.string.master_switch, false);
        master.setOnCheckedChangeListener((b, on) -> {
            SharedPreferences prefs = backend.prefs();
            if (prefs != null && b.isPressed()) {
                prefs.edit().putBoolean(Keys.MASTER, on).apply();
                adapter.notifyDataSetChanged();
            }
        });
        root.addView(master, Ui.matchWrap());

        verbose = Ui.switchView(this, R.string.verbose_switch, false);
        verbose.setOnCheckedChangeListener((b, on) -> {
            SharedPreferences prefs = backend.prefs();
            if (prefs != null && b.isPressed()) prefs.edit().putBoolean(Keys.VERBOSE_LOG, on).apply();
        });
        root.addView(verbose, Ui.matchWrap());

        search = new EditText(this);
        search.setHint(R.string.search_hint);
        search.setSingleLine(true);
        LinearLayout.LayoutParams elp = Ui.matchWrap();
        elp.setMargins(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        root.addView(search, elp);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { rebuild(); }
        });

        ListView list = new ListView(this);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, pos, id) -> {
            Row r = adapter.rows.get(pos);
            if (r.app == null) return;
            startActivity(new Intent(this, AppActivity.class)
                    .putExtra(AppActivity.EXTRA_PKG, r.app.pkg)
                    .putExtra(AppActivity.EXTRA_IN_SCOPE, r.inScope));
        });
        list.setOnItemLongClickListener((parent, view, pos, id) -> {
            Row r = adapter.rows.get(pos);
            if (r.app == null || !backend.canEditScope()) return false;
            confirmScopeChange(r);
            return true;
        });
        root.addView(list, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!UiSettings.language(this).equals(language)) {
            recreate();
            return;
        }
        backend.setListener(this);
        backend.refresh();
        render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        backend.setListener(null);
    }

    @Override
    public void onBackendChanged() {
        runOnUiThread(this::render);
    }

    private void render() {
        status.setText(backend.status(this));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(Ui.dp(this, 10));
        bg.setColor(backend.hasProblem() ? 0x33e0a030 : 0x2234a853);
        status.setBackground(bg);

        SharedPreferences prefs = backend.prefs();
        master.setEnabled(prefs != null);
        verbose.setEnabled(prefs != null);
        if (prefs != null) {
            master.setChecked(prefs.getBoolean(Keys.MASTER, true));
            verbose.setChecked(prefs.getBoolean(Keys.VERBOSE_LOG, false));
        }
        boolean needAll = backend.scope() == null || showAll;
        if (needAll && allApps == null && !loadingApps) {
            loadingApps = true;  // one load at a time; each backend change re-renders
            new Thread(() -> {
                List<Ui.AppEntry> apps = Ui.installedApps(this, false);
                runOnUiThread(() -> {
                    allApps = apps;
                    loadingApps = false;
                    rebuild();
                });
            }, "adspeed-apps").start();
        }
        rebuild();
        invalidateOptionsMenu();
    }

    private static final class Row {
        final String header;
        final Ui.AppEntry app;
        final boolean inScope;

        Row(String header) {
            this.header = header;
            this.app = null;
            this.inScope = false;
        }

        Row(Ui.AppEntry app, boolean inScope) {
            this.header = null;
            this.app = app;
            this.inScope = inScope;
        }
    }

    private boolean matches(Ui.AppEntry a, String q) {
        return q.isEmpty() || a.label.toLowerCase(Locale.ROOT).contains(q) || a.pkg.toLowerCase(Locale.ROOT).contains(q);
    }

    private void rebuild() {
        String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        List<Row> rows = new ArrayList<>();
        List<String> scope = backend.scope();
        Set<String> scoped = new HashSet<>();
        if (scope != null) {
            List<Ui.AppEntry> entries = new ArrayList<>();
            for (String pkg : scope) {
                scoped.add(pkg);
                entries.add(Ui.entryFor(this, pkg));
            }
            Ui.sort(entries);
            rows.add(new Row(getString(R.string.section_scope, entries.size())));
            int shown = 0;
            for (Ui.AppEntry a : entries) {
                if (matches(a, q)) {
                    rows.add(new Row(a, true));
                    shown++;
                }
            }
            if (entries.isEmpty()) rows.add(new Row(getString(R.string.section_scope_empty)));
            else if (shown == 0) rows.add(new Row(getString(R.string.nothing_found)));
        }
        if ((scope == null || showAll) && allApps != null) {
            rows.add(new Row(getString(scope == null ? R.string.section_all : R.string.section_other)));
            for (Ui.AppEntry a : allApps) {
                if (!scoped.contains(a.pkg) && matches(a, q)) rows.add(new Row(a, false));
            }
        } else if (scope == null) {
            rows.add(new Row(getString(R.string.loading)));
        }
        adapter.rows = rows;
        adapter.notifyDataSetChanged();
    }

    private void confirmScopeChange(Row r) {
        String label = r.app.label;
        new AlertDialog.Builder(this)
                .setTitle(label)
                .setMessage(r.inScope ? R.string.scope_remove_q : R.string.scope_add_q)
                .setPositiveButton(r.inScope ? R.string.scope_remove : R.string.scope_add, (d, w) -> {
                    List<String> one = new ArrayList<>();
                    one.add(r.app.pkg);
                    if (r.inScope) backend.removeScope(one);
                    else backend.requestScope(one);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    // ------------------------------------------------------------------ menu

    private static final int M_ALL = 1, M_RESET = 2, M_REFRESH = 3, M_SETTINGS = 4;

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, M_ALL, 0, R.string.menu_show_all).setCheckable(true);
        menu.add(0, M_REFRESH, 1, R.string.menu_refresh);
        menu.add(0, M_RESET, 2, R.string.menu_reset);
        menu.add(0, M_SETTINGS, 3, R.string.settings_title);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem all = menu.findItem(M_ALL);
        all.setVisible(backend.scope() != null);
        all.setChecked(showAll);
        all.setTitle(backend.canEditScope() ? R.string.menu_show_all_add : R.string.menu_show_all);
        menu.findItem(M_RESET).setEnabled(backend.prefs() != null);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case M_ALL:
                showAll = !showAll;
                render();
                return true;
            case M_SETTINGS:
                startActivity(new Intent(this, SettingsActivity.class));
                return true;
            case M_REFRESH:
                allApps = null;
                backend.refresh();
                render();
                return true;
            case M_RESET:
                new AlertDialog.Builder(this)
                        .setTitle(R.string.reset_q)
                        .setMessage(R.string.reset_msg)
                        .setPositiveButton(R.string.reset, (d, w) -> {
                            SharedPreferences prefs = backend.prefs();
                            if (prefs != null) prefs.edit().clear().apply();
                            render();
                        })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    // ------------------------------------------------------------------ list

    private final class Adapter extends BaseAdapter {
        List<Row> rows = new ArrayList<>();

        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int i) { return rows.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int i) { return rows.get(i).app == null ? 0 : 1; }
        @Override public boolean isEnabled(int i) { return rows.get(i).app != null; }

        @Override
        public View getView(int i, View convert, ViewGroup parent) {
            Row r = rows.get(i);
            if (r.app == null) {
                TextView h = convert instanceof TextView ? (TextView) convert : Ui.header(MainActivity.this, "");
                h.setText(r.header);
                return h;
            }
            Holder h;
            if (convert == null || !(convert.getTag() instanceof Holder)) {
                h = new Holder();
                LinearLayout row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                int p = Ui.dp(MainActivity.this, 12);
                row.setPadding(Ui.dp(MainActivity.this, 16), p, Ui.dp(MainActivity.this, 16), p);
                h.icon = new ImageView(MainActivity.this);
                int s = Ui.dp(MainActivity.this, 40);
                row.addView(h.icon, new LinearLayout.LayoutParams(s, s));
                LinearLayout texts = new LinearLayout(MainActivity.this);
                texts.setOrientation(LinearLayout.VERTICAL);
                texts.setPadding(Ui.dp(MainActivity.this, 14), 0, 0, 0);
                h.title = new TextView(MainActivity.this);
                h.title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
                h.sub = new TextView(MainActivity.this);
                h.sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                texts.addView(h.title);
                texts.addView(h.sub);
                row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.setTag(h);
                convert = row;
            } else {
                h = (Holder) convert.getTag();
            }
            SharedPreferences prefs = backend.prefs();
            h.title.setText(r.app.label);
            boolean on = Ui.isOn(prefs, r.app.pkg) && (r.inScope || backend.scope() == null);
            h.title.setTextColor(on ? GREEN : Ui.attrColor(MainActivity.this, android.R.attr.textColorPrimary));
            String sub = r.inScope || backend.scope() == null
                    ? Ui.summary(MainActivity.this, prefs, r.app.pkg)
                    : getString(R.string.summary_not_in_scope);
            h.sub.setText(r.app.pkg + "\n" + sub);
            h.icon.setImageDrawable(icon(r.app));
            return convert;
        }
    }

    private static final class Holder {
        ImageView icon;
        TextView title;
        TextView sub;
    }

    private Drawable icon(Ui.AppEntry a) {
        Drawable d = icons.get(a.pkg);
        if (d == null) {
            try {
                d = a.info != null ? a.info.loadIcon(getPackageManager()) : getPackageManager().getDefaultActivityIcon();
            } catch (Throwable t) {
                d = new android.graphics.drawable.ColorDrawable(Color.GRAY);
            }
            icons.put(a.pkg, d);
        }
        return d;
    }
}
