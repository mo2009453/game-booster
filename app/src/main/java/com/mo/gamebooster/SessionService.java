package com.mo.gamebooster;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class SessionService extends Service {
  final Handler h = new Handler(Looper.getMainLooper());
  TextView v;
  String game;
  long start;
  int level0 = -1, level, ticks;
  float temp, max;
  volatile String ping = "-";

  public IBinder onBind(Intent i) { return null; }

  public int onStartCommand(Intent i, int f, int id) {
    if (i == null || start != 0) return START_NOT_STICKY;
    game = i.getStringExtra("game");
    start = SystemClock.elapsedRealtime();
    getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("s", "Session", NotificationManager.IMPORTANCE_LOW));
    startForeground(1, new Notification.Builder(this, "s").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("جلسة لعب شغالة")
      .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build());
    if (Settings.canDrawOverlays(this)) {
      v = new TextView(this);
      v.setTextColor(0xff00ff88);
      v.setBackgroundColor(0x99000000);
      v.setPadding(16, 8, 16, 8);
      v.setOnLongClickListener(x -> { new Thread(() -> Sh.restore(getApplicationContext())).start(); stopSelf(); return true; });
      WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, -3);
      lp.gravity = Gravity.TOP | Gravity.START;
      lp.x = 60;
      getSystemService(WindowManager.class).addView(v, lp);
    }
    tick();
    return START_NOT_STICKY;
  }

  void tick() {
    Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    level = b.getIntExtra("level", 0);
    temp = b.getIntExtra("temperature", 0) / 10f;
    if (level0 < 0) level0 = level;
    max = Math.max(max, temp);
    if (ticks % 6 == 0) new Thread(this::ping).start();
    if (ticks % 12 == 0 && temp >= 43) alert("الموبايل سخن، قلل الدقة أو ريّح شوية");
    if (ticks == 0 && level <= 20) alert("البطارية قليلة");
    if (ticks > 0 && ticks % 540 == 0) alert("بقالك 45 دقيقة، خد راحة");
    if (v != null) v.setText(temp + "°  🔋" + level + "%  📶" + ping);
    ticks++;
    h.postDelayed(this::tick, 5000);
  }

  void alert(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

  void ping() {
    try {
      java.lang.Process p = Runtime.getRuntime().exec("ping -c 1 -W 2 8.8.8.8");
      BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
      String out = "✖";
      for (String l; (l = r.readLine()) != null; )
        if (l.contains("time=")) out = l.substring(l.indexOf("time=") + 5);
      ping = out;
    } catch (IOException e) { ping = "✖"; }
  }

  public void onDestroy() {
    h.removeCallbacksAndMessages(null);
    if (v != null) getSystemService(WindowManager.class).removeView(v);
    if (start != 0) {
      long sec = (SystemClock.elapsedRealtime() - start) / 1000;
      SharedPreferences p = Sh.prefs(this);
      String line = new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date()) + " | " + game + "\n" + sec / 60 + " دقيقة، بطارية -" + (level0 - level) + "%، أعلى حرارة " + max + "°\n\n";
      String all = line + p.getString("reports", "");
      p.edit().putString("reports", all.substring(0, Math.min(all.length(), 3000))).putLong("time_" + game, p.getLong("time_" + game, 0) + sec).apply();
    }
  }
}
