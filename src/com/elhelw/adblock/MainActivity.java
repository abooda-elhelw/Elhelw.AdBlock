package com.elhelw.adblock;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashSet;
import java.util.Set;

public class MainActivity extends Activity {

    private static final int BG = Color.parseColor("#0B0B0F");
    private static final int CARD = Color.parseColor("#141420");
    private static final int LIME = Color.parseColor("#39FF14");
    private static final int TEXT = Color.parseColor("#FFFFFF");
    private static final int DIM = Color.parseColor("#9A9AA8");

    private static final String[] LIST_URLS = {
            "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
            "https://adaway.org/hosts.txt"
    };

    private SharedPreferences sp;
    private HostsEngine engine;
    private TextView status;
    private TextView log;
    private Button toggle;
    private EditText whitelistInput;
    private boolean busy;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("adblock", MODE_PRIVATE);
        engine = new HostsEngine(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Elhelw AdBlock");
        title.setTextColor(TEXT);
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("حجب الإعلانات على مستوى الجهاز — مواقع وتطبيقات");
        sub.setTextColor(DIM);
        sub.setTextSize(13);
        sub.setPadding(0, dp(4), 0, dp(18));
        root.addView(sub);

        status = new TextView(this);
        status.setTextColor(LIME);
        status.setTextSize(13);
        status.setTypeface(Typeface.MONOSPACE);
        status.setBackgroundColor(CARD);
        status.setPadding(dp(14), dp(14), dp(14), dp(14));
        root.addView(status, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        toggle = new Button(this);
        toggle.setText("...");
        toggle.setTextColor(Color.BLACK);
        toggle.setBackgroundColor(LIME);
        toggle.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54));
        tp.topMargin = dp(16);
        root.addView(toggle, tp);
        toggle.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (busy) {
                    return;
                }
                boolean now = !sp.getBoolean("enabled", false);
                sp.edit().putBoolean("enabled", now).apply();
                run(now ? "شغّلت الحجب" : "وقفت الحجب", true);
            }
        });

        Button update = new Button(this);
        update.setText("تحديث قوائم الحجب");
        update.setTextColor(TEXT);
        update.setBackgroundColor(CARD);
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        up.topMargin = dp(10);
        root.addView(update, up);
        update.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!busy) {
                    new Thread(new Runnable() {
                        public void run() {
                            doUpdate();
                        }
                    }).start();
                }
            }
        });

        whitelistInput = new EditText(this);
        whitelistInput.setHint("استثناء: مثال app.com");
        whitelistInput.setTextColor(TEXT);
        whitelistInput.setHintTextColor(DIM);
        whitelistInput.setTextSize(14);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wp.topMargin = dp(14);
        root.addView(whitelistInput, wp);

        Button allow = new Button(this);
        allow.setText("أضف استثناء وأعد التطبيق");
        allow.setTextColor(TEXT);
        allow.setBackgroundColor(CARD);
        root.addView(allow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        allow.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String d = whitelistInput.getText().toString().trim().toLowerCase();
                if (d.length() < 4 || d.indexOf('.') < 0) {
                    Toast.makeText(MainActivity.this, "اكتب دومين صحيح", Toast.LENGTH_SHORT).show();
                    return;
                }
                Set<String> w = whitelist();
                w.add(d);
                saveWhitelist(w);
                whitelistInput.setText("");
                run("استثنيت " + d, true);
            }
        });

        Button clear = new Button(this);
        clear.setText("امسح كل الاستثناءات");
        clear.setTextColor(DIM);
        clear.setBackgroundColor(CARD);
        root.addView(clear, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                saveWhitelist(new LinkedHashSet<String>());
                run("مسحت الاستثناءات", true);
            }
        });

        TextView note = new TextView(this);
        note.setText("الحجب بيمشي من موديول ماجيسك، فبيفضل شغال بعد الريستارت. لو أول مرة ولسه مش شغال، اعمل ريستارت مرة واحدة.\n"
                + "ملاحظة: إعلانات جوه تطبيقات بتحمّل من نفس سيرفر التطبيق (زي يوتيوب) مش بتنحجب بالطريقة دي.");
        note.setTextColor(DIM);
        note.setTextSize(12);
        note.setPadding(0, dp(18), 0, dp(12));
        root.addView(note);

        log = new TextView(this);
        log.setTextColor(DIM);
        log.setTextSize(11);
        log.setTypeface(Typeface.MONOSPACE);
        log.setGravity(Gravity.START);
        root.addView(log);

        setContentView(scroll);

        new Thread(new Runnable() {
            public void run() {
                engine.ensureList();
                refresh();
            }
        }).start();
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }

    private Set<String> whitelist() {
        Set<String> set = new LinkedHashSet<String>();
        String raw = sp.getString("whitelist", "");
        if (raw != null && raw.length() > 0) {
            for (String p : raw.split(",")) {
                if (p.trim().length() > 0) {
                    set.add(p.trim());
                }
            }
        }
        return set;
    }

    private void saveWhitelist(Set<String> set) {
        StringBuilder sb = new StringBuilder();
        for (String s : set) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(s);
        }
        sp.edit().putString("whitelist", sb.toString()).apply();
    }

    /** Applies the current state on a worker thread and refreshes the screen. */
    private void run(final String what, final boolean apply) {
        if (busy) {
            return;
        }
        busy = true;
        toggle.setEnabled(false);
        setLog(what + " ...");
        new Thread(new Runnable() {
            public void run() {
                String result = "";
                if (apply) {
                    result = engine.apply(sp.getBoolean("enabled", false), whitelist());
                }
                final String r = result;
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (r.length() > 0) {
                            setLog(r);
                        }
                    }
                });
                busy = false;
                runOnUiThread(new Runnable() {
                    public void run() {
                        toggle.setEnabled(true);
                    }
                });
                refresh();
            }
        }).start();
    }

    private void doUpdate() {
        setLog("بنزّل القوائم ...");
        Set<String> merged = new LinkedHashSet<String>();
        StringBuilder report = new StringBuilder();
        for (String u : LIST_URLS) {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", "ElhelwAdBlock/1.0");
                InputStream in = c.getInputStream();
                int n = BlockList.parse(in, merged);
                in.close();
                c.disconnect();
                report.append(u.replace("https://", "")).append(": ").append(n).append('\n');
            } catch (Exception e) {
                report.append(u.replace("https://", "")).append(": فشل (").append(e.getClass().getSimpleName()).append(")\n");
            }
        }
        if (merged.size() > 1000) {
            try {
                engine.save(merged);
                report.append("الإجمالي: ").append(merged.size()).append('\n');
            } catch (Exception e) {
                report.append("مش قادر أحفظ: ").append(e).append('\n');
            }
        } else {
            report.append("مفيش نت أو القوائم رجعت فاضية — سيبت اللي عندك زي ما هو\n");
        }
        final String r = report.toString();
        runOnUiThread(new Runnable() {
            public void run() {
                setLog(r);
            }
        });
        if (sp.getBoolean("enabled", false)) {
            run("بأعيد التطبيق", true);
        } else {
            refresh();
        }
    }

    private void setLog(String s) {
        final String t = s;
        runOnUiThread(new Runnable() {
            public void run() {
                log.setText(t);
            }
        });
    }

    private void refresh() {
        final HostsEngine.Status s = engine.status();
        runOnUiThread(new Runnable() {
            public void run() {
                boolean on = sp.getBoolean("enabled", false);
                toggle.setText(on ? "وقّف الحجب" : "شغّل الحجب");
                StringBuilder sb = new StringBuilder();
                sb.append("الحالة: ").append(on ? "شغال" : "متوقف").append('\n');
                sb.append("الروت: ").append(s.rootNote).append('\n');
                sb.append("المسار: ").append(s.targetNote).append('\n');
                sb.append("مثبت على /system/etc/hosts: ").append(s.mounted ? "آه" : "لأ").append('\n');
                sb.append("محجوب دلوقتي: ").append(s.liveBlocked < 0 ? "?" : String.valueOf(s.liveBlocked)).append('\n');
                sb.append("قائمة عندك: ").append(s.listCount).append('\n');
                sb.append("آخر تحديث: ").append(s.listStamp).append('\n');
                sb.append("استثناءات: ").append(whitelist().size());
                status.setText(sb.toString());
            }
        });
    }
}
