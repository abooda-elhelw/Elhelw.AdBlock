package com.elhelw.adblock;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/** Owns the on-disk blocklist and the Magisk module that serves it as /system/etc/hosts. */
public final class HostsEngine {

    public static final String MODULE_ID = "elhelw_adblock";
    public static final String OWN_DIR = "/data/adb/modules/" + MODULE_ID;
    public static final String MAGISK_HOSTS = "/data/adb/modules/hosts";
    public static final String LIVE_HOSTS = "/system/etc/hosts";

    public static final String LIST_FILE = "blocklist.txt";

    public static final class Status {
        public boolean root;
        public String rootNote = "";
        public String hostsPath = "";
        public String targetNote = "";
        public boolean mounted;
        public int liveBlocked;
        public int listCount;
        public String listStamp = "-";
    }

    private final Context ctx;

    public HostsEngine(Context c) {
        ctx = c;
    }

    private File listFile() {
        return new File(ctx.getFilesDir(), LIST_FILE);
    }

    public File blockListFile() {
        return listFile();
    }

    /** Copies the bundled list into app storage the first time the app runs. */
    public int ensureList() {
        File f = listFile();
        if (f.exists() && f.length() > 1024) {
            return count(f);
        }
        try {
            InputStream in = ctx.getAssets().open("hosts_default.txt");
            Set<String> set = new LinkedHashSet<String>();
            BlockList.parse(in, set);
            save(set);
            return set.size();
        } catch (Exception e) {
            return 0;
        }
    }

    public void save(Collection<String> domains) throws Exception {
        File tmp = new File(ctx.getFilesDir(), LIST_FILE + ".tmp");
        FileOutputStream fo = new FileOutputStream(tmp);
        OutputStreamWriter w = new OutputStreamWriter(fo, "UTF-8");
        for (String d : BlockList.sorted(domains)) {
            w.write(d);
            w.write('\n');
        }
        w.flush();
        w.close();
        File f = listFile();
        if (f.exists()) {
            f.delete();
        }
        tmp.renameTo(f);
    }

    public Set<String> load() {
        Set<String> set = new LinkedHashSet<String>();
        File f = listFile();
        if (!f.exists()) {
            return set;
        }
        try {
            BlockList.parse(new FileInputStream(f), set);
        } catch (Exception ignored) {
        }
        return set;
    }

    public int count(File f) {
        int n = 0;
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"), 65536);
            while (r.readLine() != null) {
                n++;
            }
            r.close();
        } catch (Exception ignored) {
        }
        return n;
    }

    private String[] target() {
        Root.Result r = Root.su("[ -d " + MAGISK_HOSTS + "/system/etc ] && echo MAGISK || echo OWN");
        if (r.out.contains("MAGISK")) {
            return new String[]{MAGISK_HOSTS + "/system/etc/hosts", "Magisk systemless hosts"};
        }
        return new String[]{OWN_DIR + "/system/etc/hosts", "Elhelw AdBlock module"};
    }

    private void writeModuleProp() {
        String prop = "id=" + MODULE_ID + "\n"
                + "name=Elhelw AdBlock\n"
                + "version=1.0.1\n"
                + "versionCode=1\n"
                + "author=Elhelw\n"
                + "description=System-wide ad blocking (hosts). Managed by the Elhelw AdBlock app.\n";
        Root.su("mkdir -p " + OWN_DIR + " && cat > " + OWN_DIR + "/module.prop && chmod 644 " + OWN_DIR + "/module.prop", prop);
    }

    /** Writes the hosts file and mounts it over /system/etc/hosts. */
    public String apply(boolean enabled, Collection<String> whitelist) {
        ensureList();
        Set<String> domains = load();
        StringBuilder stats = new StringBuilder();
        String body = BlockList.render(enabled ? domains : new LinkedHashSet<String>(), whitelist, stats);

        String[] t = target();
        String path = t[0];
        String dir = path.substring(0, path.lastIndexOf('/'));

        if (dir.startsWith(OWN_DIR)) {
            writeModuleProp();
        }
        Root.Result w = Root.su("mkdir -p " + dir + " && cat > " + path + " && chmod 644 " + path + " && wc -l < " + path, body);
        Root.Result m = Root.su("mount --bind " + path + " " + LIVE_HOSTS + " 2>&1; mount | grep ' " + LIVE_HOSTS + " ' | head -1");
        Root.Result v = Root.su("grep -c '^0.0.0.0 ' " + LIVE_HOSTS);

        StringBuilder log = new StringBuilder();
        log.append("write ").append(w).append('\n');
        log.append("mount ").append(m).append('\n');
        log.append("live blocked lines: ").append(v.out.trim()).append('\n');
        log.append(stats);
        return log.toString();
    }

    public Status status() {
        Status s = new Status();
        Root.Result r = Root.su("id");
        s.root = r.code == 0 && r.out.contains("uid=0");
        s.rootNote = s.root ? "تمام" : (r.code == 0 ? "مرفوض" : r.out.trim());

        String[] t = target();
        s.hostsPath = t[0];
        s.targetNote = t[1];

        Root.Result m = Root.su("mount | grep ' " + LIVE_HOSTS + " ' | head -1");
        s.mounted = m.out.contains(LIVE_HOSTS);

        Root.Result v = Root.su("grep -c '^0.0.0.0 ' " + LIVE_HOSTS + " 2>/dev/null");
        try {
            s.liveBlocked = Integer.parseInt(v.out.trim());
        } catch (Exception e) {
            s.liveBlocked = -1;
        }

        File f = listFile();
        s.listCount = f.exists() ? count(f) : 0;
        if (f.exists()) {
            java.text.SimpleDateFormat df = new java.text.SimpleDateFormat("dd/MM HH:mm");
            s.listStamp = df.format(new java.util.Date(f.lastModified()));
        }
        return s;
    }
}
