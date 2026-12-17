package io.github.waddlepip;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.RemoteViews;

final class Widgets {
  private Widgets() {}

  static void updateAll(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    for (int id : m.getAppWidgetIds(new ComponentName(c, TodayWidget.class))) update(c, m, id, false);
    for (int id : m.getAppWidgetIds(new ComponentName(c, WeekWidget.class))) update(c, m, id, true);
  }

  static void update(Context c, AppWidgetManager m, int id, boolean week) {
    Bundle o = m.getAppWidgetOptions(id);
    float dens = c.getResources().getDisplayMetrics().density;
    int wdp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250);
    int hdp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110);
    float s = Math.min(dens, 2.5f);
    int w = Math.max(200, Math.round(wdp * s)), h = Math.max(120, Math.round(hdp * s));
    Bitmap b = week ? Render.week(Store.data(c), w, h, s) : Render.today(Store.data(c), w, h, s);
    RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
    v.setImageViewBitmap(R.id.img, b);
    PendingIntent open = PendingIntent.getActivity(c, week ? 2 : 3,
        new Intent(c, MainActivity.class).putExtra("hash", week ? "week" : "today"),
        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    v.setOnClickPendingIntent(R.id.root, open);
    m.updateAppWidget(id, v);
  }
}

abstract class BaseWidget extends AppWidgetProvider {
  abstract boolean week();
  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
    for (int id : ids) Widgets.update(c, m, id, week());
    Store.schedule(c);
  }
  @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
    Widgets.update(c, m, id, week());
  }
}
