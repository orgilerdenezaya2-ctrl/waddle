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
  static final Class<?>[] ALL = {
      TodayWidget.class,
      WeekWidget.class,
      RingWidget.class,
      DoneWidget.class,
      RingsWidget.class,
      StreaksWidget.class,
      BestWidget.class,
      Heat30Widget.class,
      TrendWidget.class,
      WeekMinWidget.class,
      Weeks8Widget.class,
      WeekdaysWidget.class,
      TimeByWidget.class,
      TasksWidget.class,
      CountdownWidget.class,
      NextDeadlineWidget.class,
      PaceWidget.class,
      RepsWidget.class,
      HoursWidget.class,
      MonthWidget.class,
      ConsistWidget.class,
      FloorWidget.class,
      ScoreWidget.class,
      FocusWidget.class,
      NextStepWidget.class
  };

  static void updateAll(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    for (Class<?> k : ALL) {
      try {
        String kind = ((BaseWidget) k.getDeclaredConstructor().newInstance()).kind();
        for (int id : m.getAppWidgetIds(new ComponentName(c, k))) update(c, m, id, kind);
      } catch (Exception ignored) { }
    }
  }

  static void update(Context c, AppWidgetManager m, int id, String kind) {
    Bundle o = m.getAppWidgetOptions(id);
    float dens = c.getResources().getDisplayMetrics().density;
    int wdp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160);
    int hdp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110);
    float s = Math.min(dens, 2.5f);
    int w = Math.max(160, Math.round(wdp * s)), h = Math.max(140, Math.round(hdp * s));
    Bitmap b = Render2.draw(kind, Store.data(c), w, h, s);
    RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
    v.setImageViewBitmap(R.id.img, b);
    String hash = "week".equals(kind) || "weekmin".equals(kind) ? "week" : "today".equals(kind) || "ring".equals(kind) ? "today" : "widgets";
    PendingIntent open = PendingIntent.getActivity(c, id,
        new Intent(c, MainActivity.class).putExtra("hash", hash),
        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    v.setOnClickPendingIntent(R.id.root, open);
    m.updateAppWidget(id, v);
  }
}

abstract class BaseWidget extends AppWidgetProvider {
  abstract String kind();
  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
    for (int id : ids) Widgets.update(c, m, id, kind());
    Store.schedule(c);
  }
  @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
    Widgets.update(c, m, id, kind());
  }
}
