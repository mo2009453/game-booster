package com.mo.gamebooster;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.Bundle;
import android.widget.*;
import java.util.*;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
  LinearLayout root;
  SharedPreferences p;
  static final String[] PROFILES = {"أداء", "متوازن", "توفير", "مخصص"};
  static final String[] SCALES = {"1.0", "0.9", "0.85", "0.8", "0.7", "0.6", "0.5"};
  static final String[] FPS = {"0", "30", "45", "60", "90"};

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    p = Sh.prefs(this);
  }

  protected void onResume() {
    super.onResume();
    draw();
  }

  boolean ready() {
    if (!Shizuku.pingBinder()) { toast("شغّل Shizuku الأول"); return false; }
    if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) { Shizuku.requestPermission(1); return false; }
    return true;
  }

  void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

  void button(String text, Runnable r) {
    Button b = new Button(this);
    b.setText(text);
    b.setOnClickListener(v -> r.run());
    root.addView(b);
  }

  void text(String s) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setPadding(0, 16, 0, 16);
    root.addView(t);
  }

  Map<String, String> apps() {
    PackageManager pm = getPackageManager();
    Map<String, String> m = new TreeMap<>();
    for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
      String pkg = r.activityInfo.packageName;
      if (!pkg.equals(getPackageName())) m.put(r.loadLabel(pm) + "\n" + pkg, pkg);
    }
    return m;
  }

  void draw() {
    root = new LinearLayout(this);
    root.setOrientation(1);
    root.setPadding(32, 96, 32, 96);
    ScrollView s = new ScrollView(this);
    s.addView(root);
    setContentView(s);
    text("🎮 ألعابك (اضغط على اللعبة لتشغيلها)");
    Set<String> added = p.getStringSet("added", new HashSet<>());
    for (Map.Entry<String, String> a : apps().entrySet()) {
      String pkg = a.getValue();
      boolean game = false;
      try { game = getPackageManager().getApplicationInfo(pkg, 0).category == ApplicationInfo.CATEGORY_GAME; } catch (Exception ignored) {}
      if (game || added.contains(pkg))
        button(a.getKey().split("\n")[0] + "  •  " + p.getLong("time_" + pkg, 0) / 60 + " دقيقة", () -> settings(pkg));
    }
    button("➕ إضافة ألعاب", () -> pick("added"));
    button("🧹 تطبيقات تتقفل قبل اللعب", () -> pick("kill"));
    button("⏹ إنهاء الجلسة ورجوع الإعدادات", () -> {
      stopService(new Intent(this, SessionService.class));
      if (ready()) new Thread(() -> Sh.restore(this)).start();
    });
    text("📊 التقارير\n" + p.getString("reports", "لسه مفيش"));
    text("🧾 نتيجة آخر تشغيل\n" + p.getString("log", "-"));
  }

  void pick(String key) {
    Map<String, String> m = apps();
    String[] names = m.keySet().toArray(new String[0]);
    Set<String> set = new HashSet<>(p.getStringSet(key, new HashSet<>()));
    boolean[] on = new boolean[names.length];
    for (int i = 0; i < names.length; i++) on[i] = set.contains(m.get(names[i]));
    new AlertDialog.Builder(this)
      .setMultiChoiceItems(names, on, (d, i, c) -> { if (c) set.add(m.get(names[i])); else set.remove(m.get(names[i])); })
      .setPositiveButton("حفظ", (d, w) -> { p.edit().putStringSet(key, set).apply(); draw(); })
      .show();
  }

  Spinner spinner(LinearLayout box, String label, String[] items, int sel) {
    TextView t = new TextView(this);
    t.setText(label);
    box.addView(t);
    Spinner s = new Spinner(this);
    s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items));
    s.setSelection(sel);
    box.addView(s);
    return s;
  }

  CheckBox check(LinearLayout box, String label, String key) {
    CheckBox c = new CheckBox(this);
    c.setText(label);
    c.setChecked(p.getBoolean(key, true));
    box.addView(c);
    return c;
  }

  void settings(String g) {
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(1);
    box.setPadding(48, 24, 48, 0);
    Spinner prof = spinner(box, "البروفايل", PROFILES, p.getInt("prof_" + g, 1));
    Spinner sc = spinner(box, "الدقة (للمخصص)", SCALES, p.getInt("sc_" + g, 0));
    Spinner fps = spinner(box, "سقف الفريمات (للمخصص، 0 = بدون)", FPS, p.getInt("fps_" + g, 0));
    String[] labels = {"تثبيت 90Hz", "منع الإشعارات", "تثبيت السطوع", "قفل الدوران", "الشاشة ما تطفيش", "تجهيز اللعبة (أول مرة بطيء)"};
    CheckBox[] c = new CheckBox[labels.length];
    for (int i = 0; i < labels.length; i++) c[i] = check(box, labels[i], "opt" + i + g);
    ScrollView sv = new ScrollView(this);
    sv.addView(box);
    new AlertDialog.Builder(this).setView(sv).setPositiveButton("▶ تشغيل", (d, w) -> {
      SharedPreferences.Editor e = p.edit()
        .putInt("prof_" + g, prof.getSelectedItemPosition())
        .putInt("sc_" + g, sc.getSelectedItemPosition())
        .putInt("fps_" + g, fps.getSelectedItemPosition());
      boolean[] o = new boolean[c.length];
      for (int i = 0; i < c.length; i++) { o[i] = c[i].isChecked(); e.putBoolean("opt" + i + g, o[i]); }
      e.apply();
      int n = prof.getSelectedItemPosition();
      String scale = n == 0 ? "0.7" : n == 1 ? "0.85" : n == 2 ? "0.6" : SCALES[sc.getSelectedItemPosition()];
      String cap = n == 0 ? "90" : n == 1 ? "60" : n == 2 ? "45" : FPS[fps.getSelectedItemPosition()];
      if (ready()) new Thread(() -> start(g, scale, cap, o)).start();
    }).show();
  }

  void step(StringBuilder log, String cmd) {
    String r = Sh.run(cmd);
    log.append(r.startsWith("ERR") || r.contains("Error") ? "❌ " : "✅ ").append(cmd).append('\n').append(r).append('\n');
  }

  void start(String g, String scale, String cap, boolean[] o) {
    Sh.restore(this);
    Sh.saveOriginals(this);
    p.edit().putString("game", g).commit();
    StringBuilder log = new StringBuilder();
    Sh.run("appops set " + getPackageName() + " SYSTEM_ALERT_WINDOW allow");
    Sh.run("pm grant " + getPackageName() + " android.permission.POST_NOTIFICATIONS");
    for (String k : p.getStringSet("kill", new HashSet<>())) if (!k.equals(g)) Sh.run("am force-stop " + k);
    Sh.run("am force-stop " + g);
    String args = (scale.equals("1.0") ? "" : " --downscale " + scale) + (cap.equals("0") ? "" : " --fps " + cap);
    if (!args.isEmpty()) {
      step(log, "cmd game set" + args + " " + g);
      step(log, "cmd game mode custom " + g);
    }
    if (o[0]) { step(log, "settings put system peak_refresh_rate 90.0"); step(log, "settings put system min_refresh_rate 90.0"); }
    if (o[1]) step(log, "cmd notification set_dnd priority");
    if (o[2]) step(log, "settings put system screen_brightness_mode 0");
    if (o[3]) step(log, "settings put system accelerometer_rotation 0");
    if (o[4]) step(log, "settings put system screen_off_timeout 1800000");
    if (o[5]) step(log, "cmd package compile -m speed " + g);
    p.edit().putString("log", log.toString()).commit();
    runOnUiThread(() -> {
      startForegroundService(new Intent(this, SessionService.class).putExtra("game", g));
      Intent i = getPackageManager().getLaunchIntentForPackage(g);
      if (i != null) startActivity(i);
    });
  }
}
