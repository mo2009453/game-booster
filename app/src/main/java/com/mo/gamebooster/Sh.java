package com.mo.gamebooster;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import rikka.shizuku.Shizuku;

class Sh {
  static final String[] KEYS = {"min_refresh_rate", "peak_refresh_rate", "screen_brightness_mode", "accelerometer_rotation", "screen_off_timeout"};

  static SharedPreferences prefs(Context c) { return c.getSharedPreferences("gb", 0); }

  static String run(String cmd) {
    try {
      Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
      m.setAccessible(true);
      Process p = (Process) m.invoke(null, new String[]{"sh", "-c", cmd + " 2>&1"}, null, null);
      BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
      StringBuilder s = new StringBuilder();
      for (String l; (l = r.readLine()) != null; ) s.append(l).append('\n');
      int code = p.waitFor();
      return (code == 0 ? "" : "ERR " + code + " ") + s.toString().trim();
    } catch (Exception e) { return "ERR " + e; }
  }

  static void saveOriginals(Context c) {
    SharedPreferences p = prefs(c);
    if (p.getBoolean("active", false)) return;
    SharedPreferences.Editor e = p.edit();
    for (String k : KEYS) e.putString("old_" + k, run("settings get system " + k));
    e.putString("old_zen", run("settings get global zen_mode"));
    e.putBoolean("active", true).commit();
  }

  static void restore(Context c) {
    SharedPreferences p = prefs(c);
    if (!p.getBoolean("active", false)) return;
    for (String k : KEYS) {
      String v = p.getString("old_" + k, "null");
      if (v.startsWith("ERR")) continue;
      run(v.equals("null") ? "settings delete system " + k : "settings put system " + k + " " + v);
    }
    if (p.getString("old_zen", "0").equals("0")) run("cmd notification set_dnd off");
    String g = p.getString("game", "");
    run("cmd game reset " + g);
    run("cmd game mode standard " + g);
    p.edit().putBoolean("active", false).commit();
  }
}
