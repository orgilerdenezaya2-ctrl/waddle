package io.github.waddlepip;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.util.Calendar;
import java.util.Locale;

/** Cached snapshot of today's projects, written by the web app and refreshed in the background. */
final class Store {
  private Store() {}
  static final String APP_URL = "https://orgilerdenezaya2-ctrl.github.io/waddle/";

  static SharedPreferences prefs(Context c) { return c.getSharedPreferences("waddle", Context.MODE_PRIVATE); }

  static JSONObject data(Context c) {
    try { return new JSONObject(prefs(c).getString("data", "{}")); } catch (Exception e) { return new JSONObject(); }
  }

  static void save(Context c, JSONObject d) { prefs(c).edit().putString("data", d.toString()).apply(); }

  /** The day ends at 1 AM, matching the web app. */
  static String today() {
    Calendar cal = Calendar.getInstance();
    cal.add(Calendar.HOUR_OF_DAY, -1);
    return String.format(Locale.US, "%04d-%02d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
  }

  /** Minutes since midnight; 00:xx counts as 24:xx so the evening window runs past midnight. */
  static int nowMin() {
    Calendar cal = Calendar.getInstance();
    int h = cal.get(Calendar.HOUR_OF_DAY), m = cal.get(Calendar.MINUTE);
    return h * 60 + m + (h < 1 ? 1440 : 0);
  }

  /** Monday = 0 for the given yyyy-mm-dd. */
  static int weekday(String ymd) {
    Calendar cal = Calendar.getInstance();
    String[] p = ymd.split("-");
    cal.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]), 12, 0, 0);
    return (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7;
  }

  static void schedule(Context c) {
    AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    PendingIntent pi = PendingIntent.getBroadcast(c, 1, new Intent(c, Tick.class),
        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    am.setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 60_000L,
        AlarmManager.INTERVAL_FIFTEEN_MINUTES, pi);
  }
}
