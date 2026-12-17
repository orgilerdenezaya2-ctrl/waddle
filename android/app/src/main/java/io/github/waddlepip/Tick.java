package io.github.waddlepip;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Runs about every 15 minutes: refreshes data, redraws widgets, sends at most one reminder per half hour. */
public class Tick extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    final PendingResult pr = goAsync();
    final Context app = c.getApplicationContext();
    new Thread(() -> {
      try { Sync.run(app); Widgets.updateAll(app); remind(app); }
      catch (Exception ignored) { }
      finally { pr.finish(); }
    }).start();
  }

  static void remind(Context c) throws Exception {
    JSONObject d = Store.data(c);
    JSONArray ps = d.optJSONArray("projects");
    if (ps == null || !Store.today().equals(d.optString("date"))) return;
    int min = Store.nowMin();
    String block = d.optString("date") + "#" + (min / 30);
    if (block.equals(Store.prefs(c).getString("lastBlock", ""))) return;
    List<String> unfinished = new ArrayList<>();
    List<String> reps = new ArrayList<>();
    for (int k = 0; k < ps.length(); k++) {
      JSONObject p = ps.getJSONObject(k);
      if (!p.optBoolean("active", true) || p.optBoolean("rest")) continue;
      int t = (int) Math.max(1, p.optDouble("target", 1));
      int done = (int) p.optDouble("logged", 0);
      if (done >= t) continue;
      String name = p.optString("name");
      unfinished.add(name);
      if ("repeat".equals(p.optString("kind")) && min >= 780) {
        int due = 0;
        for (int s = 0; s < t; s++) {
          int slot = (int) Math.round(780 + (t > 1 ? s * 480.0 / (t - 1) : 0));
          if (slot <= min) due++;
        }
        int missed = due - done;
        if (missed >= 2) reps.add("You missed " + name + (missed == 2 ? " twice" : " " + missed + " times") + " in a row (" + done + " of " + t + ").");
        else if (missed == 1) reps.add("Time for " + name + "! " + done + " of " + t + " done.");
      }
    }
    String title = null, body = null;
    if (min >= 21 * 60 + 30 && min <= 25 * 60) {
      if (!unfinished.isEmpty()) { title = "Did you do the thing?"; body = join(unfinished) + (unfinished.size() > 1 ? " aren’t" : " isn’t") + " done yet today."; }
    } else if (!reps.isEmpty()) { title = "Pip’s reminder"; body = String.join(" ", reps); }
    if (title == null) return;
    Store.prefs(c).edit().putString("lastBlock", block).apply();
    notify(c, title, body);
  }

  static String join(List<String> a) {
    if (a.size() < 2) return a.isEmpty() ? "" : a.get(0);
    return String.join(", ", a.subList(0, a.size() - 1)) + " and " + a.get(a.size() - 1);
  }

  static void notify(Context c, String title, String body) {
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    Notification.Builder b;
    if (Build.VERSION.SDK_INT >= 26) {
      nm.createNotificationChannel(new NotificationChannel("reminders", "Reminders", NotificationManager.IMPORTANCE_HIGH));
      b = new Notification.Builder(c, "reminders");
    } else {
      b = new Notification.Builder(c);
    }
    PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    b.setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle(title).setContentText(body)
        .setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(open).setAutoCancel(true)
        .setColor(0xFF22E4FF);
    nm.notify(7, b.build());
  }
}
