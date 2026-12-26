package com.elhelw.adblock;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeSet;

/** Parses hosts-style blocklists and renders the live hosts file. */
public final class BlockList {

    private BlockList() {
    }

    private static final String[] NEVER = {
            "localhost", "localhost.localdomain", "ip6-localhost", "ip6-loopback",
            "broadcasthost", "local", "0.0.0.0"
    };

    /** Adds every hostname found in the stream to out. Returns number added. */
    public static int parse(InputStream in, Set<String> out) throws IOException {
        int added = 0;
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"), 32768);
        String line;
        while ((line = r.readLine()) != null) {
            int hash = line.indexOf('#');
            if (hash >= 0) {
                line = line.substring(0, hash);
            }
            line = line.trim();
            if (line.length() == 0) {
                continue;
            }
            String host = null;
            String[] parts = line.split("\\s+");
            if (parts.length == 1) {
                host = parts[0];
            } else if (parts.length >= 2) {
                // hosts form: address host [host...]
                String first = parts[0];
                if (first.equals("0.0.0.0") || first.equals("127.0.0.1") || first.equals("::1")) {
                    for (int i = 1; i < parts.length; i++) {
                        if (addOne(parts[i], out)) {
                            added++;
                        }
                    }
                    continue;
                }
                host = parts[0];
            }
            if (host != null && addOne(host, out)) {
                added++;
            }
        }
        r.close();
        return added;
    }

    private static boolean addOne(String raw, Set<String> out) {
        String h = raw.trim().toLowerCase();
        if (h.endsWith(".")) {
            h = h.substring(0, h.length() - 1);
        }
        if (h.length() < 4 || h.length() > 253) {
            return false;
        }
        if (h.indexOf('.') < 0) {
            return false;
        }
        for (int i = 0; i < h.length(); i++) {
            char c = h.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '.' || c == '-' || c == '_';
            if (!ok) {
                return false;
            }
        }
        for (String n : NEVER) {
            if (h.equals(n) || h.endsWith("." + n)) {
                return false;
            }
        }
        return out.add(h);
    }

    /** True when the domain, or a parent of it, is whitelisted. */
    public static boolean allowed(String domain, Collection<String> whitelist) {
        if (whitelist == null || whitelist.isEmpty()) {
            return false;
        }
        for (String w : whitelist) {
            if (w == null || w.length() == 0) {
                continue;
            }
            String x = w.trim().toLowerCase();
            if (x.startsWith(".")) {
                x = x.substring(1);
            }
            if (domain.equals(x) || domain.endsWith("." + x)) {
                return true;
            }
        }
        return false;
    }

    /** Renders the hosts body for the given domains, skipping whitelisted ones. */
    public static String render(Collection<String> domains, Collection<String> whitelist, StringBuilder stats) {
        StringBuilder sb = new StringBuilder(domains.size() * 32 + 256);
        sb.append("127.0.0.1 localhost\n");
        sb.append("::1 localhost\n");
        int count = 0;
        int skipped = 0;
        for (String d : domains) {
            if (allowed(d, whitelist)) {
                skipped++;
                continue;
            }
            sb.append("0.0.0.0 ").append(d).append('\n');
            count++;
        }
        if (stats != null) {
            stats.append("blocked=").append(count).append(" whitelisted=").append(skipped);
        }
        return sb.toString();
    }

    /** Sorted copy, used for saving a merged list. */
    public static TreeSet<String> sorted(Collection<String> in) {
        return new TreeSet<String>(in);
    }

    public static Set<String> newSet() {
        return new LinkedHashSet<String>();
    }
}
