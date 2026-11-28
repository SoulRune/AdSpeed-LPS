package com.soulrune.adspeed.flavor;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Process;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import com.soulrune.adspeed.BuildConfig;
import com.soulrune.adspeed.R;
import com.soulrune.adspeed.core.Keys;
import com.soulrune.adspeed.ui.Backend;
import com.soulrune.adspeed.ui.UiSettings;

/**
 * Classic Xposed API. The scope is read with root from the LSPosed/Vector database
 * (modules_config.db and its WAL); Vector is detected by its auto_include table. Without
 * root or the database, all apps are listed. Settings: MODE_WORLD_READABLE prefs.
 * With Vector, the scope can also be changed from here through its CLI
 * (/data/adb/modules/zygisk_vector/cli), for apps its own scope screen fails to list.
 */
public final class FlavorBackend implements Backend {

    private static final String DB_NAME = "modules_config.db";

    /** Output: path, db size, WAL size (one per line), then the db and WAL bytes. */
    private static final String SU_SCRIPT =
            "db=''; for f in /data/adb/lspd/config/" + DB_NAME + " /data/adb/*/config/" + DB_NAME + "; do "
                    + "[ -f \"$f\" ] && { db=\"$f\"; break; }; done; "
                    + "[ -z \"$db\" ] && { echo none; exit 3; }; "
                    + "echo \"$db\"; wc -c < \"$db\"; "
                    + "if [ -f \"$db-wal\" ]; then wc -c < \"$db-wal\"; else echo 0; fi; "
                    + "cat \"$db\"; [ -f \"$db-wal\" ] && cat \"$db-wal\"; exit 0";

    /**
     * Finds Vector's command-line tool (also in a fork or a moved install). Prints
     * "path|how" or "none". In order:
     *   daemon: the module directory the running daemon loaded its daemon.apk from (seen in
     *           /proc/PID/maps; the process is named vectord, or lspd / *xposed* in forks);
     *   id:     /data/adb/modules/zygisk_vector with id=zygisk_vector in module.prop;
     *   fork:   any other enabled module with daemon.apk and a CLI script.
     * Every candidate must be enabled (no disable / remove), have module.prop, and its script
     * must start a *.daemon.Cli class. Script names: cli, vector-cli.
     */
    static final String CLI_DETECT =
            "M=/data/adb/modules; P=/proc; "
                    + "en(){ [ -f \"$1/module.prop\" ] && [ ! -f \"$1/disable\" ] && [ ! -f \"$1/remove\" ]; }; "
                    + "cli(){ for n in cli vector-cli; do "
                    + "[ -f \"$1/$n\" ] && grep -q 'daemon\\.Cli' \"$1/$n\" 2>/dev/null && { echo \"$1/$n\"; return 0; }; "
                    + "done; return 1; }; "
                    + "for p in $P/[0-9]*; do "
                    + "[ -r \"$p/cmdline\" ] || continue; "
                    + "n=$(tr '\\000' '\\n' 2>/dev/null < \"$p/cmdline\" | head -n 1); "
                    + "case \"$n\" in *vector*|*lspd*|*xposed*) ;; *) continue;; esac; "
                    + "a=$(grep -o '/data/adb/[^ ]*/daemon\\.apk' \"$p/maps\" 2>/dev/null | head -n 1); "
                    + "[ -n \"$a\" ] || continue; d=${a%/daemon.apk}; "
                    + "en \"$d\" && c=$(cli \"$d\") && { echo \"$c|daemon\"; exit 0; }; "
                    + "done; "
                    + "d=$M/zygisk_vector; "
                    + "en \"$d\" && grep -qx 'id=zygisk_vector' \"$d/module.prop\" && c=$(cli \"$d\") && { echo \"$c|id\"; exit 0; }; "
                    + "for d in $M/*; do "
                    + "[ -f \"$d/daemon.apk\" ] && en \"$d\" && c=$(cli \"$d\") && { echo \"$c|fork\"; exit 0; }; "
                    + "done; echo none";

    /** Package names only: they end up in a root shell command. */
    private static final java.util.regex.Pattern PKG = java.util.regex.Pattern.compile("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+");

    private volatile String cliPath;     // Vector CLI, or null
    private volatile String cliSource;   // how it was found: daemon / id / fork
    private volatile boolean cliChecked;
    private volatile String editError;

    private Context app;
    private volatile SharedPreferences prefs;
    private volatile boolean moduleActive;
    private volatile List<String> scope;
    private volatile String framework;   // "LSPosed" / "Vector"
    private volatile String scopeError;
    private volatile boolean scopeLoaded;
    private volatile Listener listener;

    @SuppressLint("WorldReadableFiles")
    @Override
    public void init(Context ctx) {
        app = ctx.getApplicationContext();
        try {
            //noinspection deprecation
            prefs = app.getSharedPreferences(Keys.PREFS_GROUP, Context.MODE_WORLD_READABLE);
            moduleActive = true; // allowed only while the module is active
        } catch (SecurityException notActive) {
            prefs = app.getSharedPreferences(Keys.PREFS_GROUP, Context.MODE_PRIVATE);
            moduleActive = false;
        }
        refresh();
    }

    @Override
    public void setListener(Listener l) {
        listener = l;
    }

    @Override
    public void refresh() {
        new Thread(() -> {
            try {
                scope = readScopeWithRoot();
                scopeError = null;
                // Not gated on the database guess: some Vector versions (2.1) have no auto_include
                // table and read as LSPosed. A CLI that is found settles it.
                // Retried on the next refresh if su failed (prompt timed out, denied once).
                if (!cliChecked && UiSettings.rootScope(app)) cliChecked = detectCli();
            } catch (Throwable t) {
                scope = null;
                scopeError = t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
            }
            scopeLoaded = true;
            Listener l = listener;
            if (l != null) l.onBackendChanged();
        }, "adspeed-scope").start();
    }

    private List<String> readScopeWithRoot() throws Exception {
        File dir = new File(app.getCacheDir(), "lspd");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        File db = new File(dir, DB_NAME);
        File wal = new File(dir, DB_NAME + "-wal");
        for (File f : new File[]{db, wal, new File(dir, DB_NAME + "-shm")}) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
        copyWithRoot(db, wal);

        int userId = Process.myUid() / 100000;
        List<String> out = new ArrayList<>();
        try (SQLiteDatabase d = SQLiteDatabase.openDatabase(db.getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
            try (Cursor t = d.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='auto_include'", null)) {
                framework = t.moveToFirst() ? "Vector" : "LSPosed";
            }
            try (Cursor c = d.rawQuery(
                    "SELECT s.app_pkg_name FROM scope s JOIN modules m ON s.mid = m.mid "
                            + "WHERE m.module_pkg_name = ? AND s.user_id = ?",
                    new String[]{BuildConfig.APPLICATION_ID, String.valueOf(userId)})) {
                while (c.moveToNext()) {
                    String p = c.getString(0);
                    if (p != null && !p.equals("system") && !p.equals("android")
                            && !p.equals(BuildConfig.APPLICATION_ID) && !out.contains(p)) {
                        out.add(p);
                    }
                }
            }
        }
        return out;
    }

    /** Single su call. */
    private static void copyWithRoot(File db, File wal) throws Exception {
        java.lang.Process p;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", SU_SCRIPT});
        } catch (IOException noSu) {
            throw new IllegalStateException("no root (su not found)");
        }
        Thread dog = watchdog(p, 30);
        try {
            p.getOutputStream().close();
            try (InputStream in = new BufferedInputStream(p.getInputStream())) {
                String path = readLine(in);
                if (path == null) throw new IllegalStateException("root denied");
                if (path.equals("none")) throw new IllegalStateException("no LSPosed/Vector database");
                long dbSize = parseSize(readLine(in));
                long walSize = parseSize(readLine(in));
                copy(in, db, dbSize);
                if (walSize > 0) copy(in, wal, walSize);
            }
            if (!p.waitFor(20, TimeUnit.SECONDS)) throw new IllegalStateException("root timeout");
        } finally {
            dog.interrupt();
            p.destroy();
        }
    }

    /**
     * Kills the su process after timeoutSec. Reads block until the process exits, so a hung
     * su prompt or script would otherwise never reach waitFor's timeout.
     */
    private static Thread watchdog(java.lang.Process p, int timeoutSec) {
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(timeoutSec * 1000L);
                p.destroy();
            } catch (InterruptedException done) {
                // finished in time
            }
        }, "adspeed-su-timeout");
        t.setDaemon(true);
        t.start();
        return t;
    }

    /** Sets cliPath / cliSource from CLI_DETECT. False if the root shell itself failed. */
    private boolean detectCli() {
        cliPath = null;
        cliSource = null;
        try {
            String out = runRoot(CLI_DETECT, 20).out.trim();
            String last = out.isEmpty() ? "" : out.substring(out.lastIndexOf('\n') + 1).trim();
            int bar = last.lastIndexOf('|');
            if (bar <= 0) return true;
            String path = last.substring(0, bar);
            if (!path.startsWith("/data/adb/") || path.indexOf('\'') >= 0 || path.contains("..")) return true;
            cliPath = path;
            cliSource = last.substring(bar + 1);
        } catch (Exception rootFailed) {
            return false;
        }
        return true;
    }

    private static final class RootResult {
        final int code;
        final String out;
        final String err;

        RootResult(int code, String out, String err) {
            this.code = code;
            this.out = out;
            this.err = err;
        }
    }

    /** Runs one root shell command and waits for it. */
    private static RootResult runRoot(String cmd, int timeoutSec) throws Exception {
        java.lang.Process p;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
        } catch (IOException noSu) {
            throw new IllegalStateException("no root (su not found)");
        }
        Thread dog = watchdog(p, timeoutSec);
        try {
            p.getOutputStream().close();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ByteArrayOutputStream err = new ByteArrayOutputStream();
            Thread t = new Thread(() -> drain(p.getErrorStream(), err), "adspeed-su-err");
            t.start();
            drain(p.getInputStream(), out);
            if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) throw new IllegalStateException("root timeout");
            t.join(1000);
            return new RootResult(p.exitValue(), out.toString("UTF-8"), err.toString("UTF-8"));
        } finally {
            dog.interrupt();
            p.destroy();
        }
    }

    private static void drain(InputStream in, ByteArrayOutputStream out) {
        byte[] buf = new byte[8192];
        try {
            int r;
            while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
        } catch (IOException ignored) {
        }
    }

    /**
     * cli scope add|rm <module> <pkg>/<user> ..., the same command as from a root shell.
     * Null on success, else what the CLI printed.
     */
    private String cliScope(String action, List<String> packages) {
        String cli = cliPath;
        if (cli == null) return "Vector CLI not found";
        int user = Process.myUid() / 100000;
        StringBuilder cmd = new StringBuilder("'").append(cli).append("' scope ").append(action)
                .append(' ').append(BuildConfig.APPLICATION_ID);
        int n = 0;
        for (String p : packages) {
            if (p == null || !PKG.matcher(p).matches()) continue;
            cmd.append(' ').append(p).append('/').append(user);
            n++;
        }
        if (n == 0) return "no valid package";
        try {
            RootResult r = runRoot(cmd.toString(), 60);
            if (r.code == 0) return null;
            String msg = (r.err + "\n" + r.out).trim();
            return msg.isEmpty() ? "Vector CLI exit code " + r.code : msg;
        } catch (Exception e) {
            return e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        }
    }

    private void editScope(String action, List<String> packages) {
        if (packages == null || packages.isEmpty()) return;
        new Thread(() -> {
            editError = cliScope(action, packages);
            refresh();
        }, "adspeed-scope-edit").start();
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != -1 && c != '\n') b.write(c);
        if (c == -1 && b.size() == 0) return null;
        return b.toString("UTF-8").trim();
    }

    private static long parseSize(String s) {
        try {
            return s == null ? 0 : Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void copy(InputStream in, File dst, long size) throws IOException {
        try (OutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[64 * 1024];
            long left = size;
            while (left > 0) {
                int r = in.read(buf, 0, (int) Math.min(buf.length, left));
                if (r < 0) throw new EOFException("database copy cut short");
                out.write(buf, 0, r);
                left -= r;
            }
        }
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
        if (!moduleActive) return ctx.getString(R.string.status_universal_inactive);
        if (!scopeLoaded) return ctx.getString(R.string.status_universal_loading);
        if (scope == null) return ctx.getString(R.string.status_universal_no_scope, String.valueOf(scopeError));
        String s = ctx.getString(canEditScope() ? R.string.status_universal_ok_cli : R.string.status_universal_ok, frameworkName());
        String e = editError;
        return e == null ? s : s + "\n" + ctx.getString(R.string.status_cli_failed, e);
    }

    @Override
    public boolean hasProblem() {
        return !moduleActive || (scopeLoaded && scope == null) || editError != null;
    }

    @Override
    public boolean canEditScope() {
        return cliPath != null && scope != null && UiSettings.rootScope(app);
    }

    /** Vector when its CLI was found, otherwise the database guess. */
    private String frameworkName() {
        return cliPath != null ? "Vector" : framework;
    }

    @Override
    public boolean hasRootScopeOption() {
        return true;
    }

    @Override
    public String rootScopeStatus(Context ctx) {
        if (!UiSettings.rootScope(ctx)) return ctx.getString(R.string.root_scope_off);
        if (!scopeLoaded) return ctx.getString(R.string.status_universal_loading);
        if (scope == null) return ctx.getString(R.string.root_scope_no_root, String.valueOf(scopeError));
        if (!cliChecked) return ctx.getString(R.string.status_universal_loading);
        if (cliPath == null) return ctx.getString(R.string.root_scope_no_cli, frameworkName());
        String how = "daemon".equals(cliSource) ? ctx.getString(R.string.root_scope_via_daemon)
                : "id".equals(cliSource) ? ctx.getString(R.string.root_scope_via_id)
                : ctx.getString(R.string.root_scope_via_fork);
        return ctx.getString(R.string.root_scope_ready, cliPath, how);
    }

    @Override
    public void requestScope(List<String> packages) {
        editScope("add", packages);
    }

    @Override
    public void removeScope(List<String> packages) {
        editScope("rm", packages);
    }
}
