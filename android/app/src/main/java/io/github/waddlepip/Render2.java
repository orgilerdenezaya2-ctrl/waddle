package io.github.waddlepip;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;

/** All the extra home-screen widgets. Each draws from the snapshot the app saves. */
final class Render2 {
  private Render2() {}
  static final int NEON = Render.NEON, INK = Render.INK, MUT = Render.MUT;

  static Bitmap draw(String k, JSONObject d, int w, int h, float s) {
    if ("today".equals(k)) return Render.today(d, w, h, s);
    if ("week".equals(k)) return Render.week(d, w, h, s);
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    Canvas cv = Render.frame(b, s);
    JSONObject a = d.optJSONObject("agg");
    if (a == null) { Render.empty(cv, w, h, s, "Open Waddle once to load"); return b; }
    float pad = 12 * s;
    RectF area = new RectF(pad, pad + 20 * s, w - pad, h - pad);
    try {
      switch (k) {
        case "ring": title(cv, s, "Today"); { float r = Math.min(area.width(), area.height()) / 2 - 6 * s; double v = d.optDouble("overall", 0);
          Render.ring(cv, area.centerX(), area.centerY(), r, Math.max(6 * s, r * .2f), (float) v, NEON, pct(v), r * .5f); } break;
        case "done": { title(cv, s, "Done today"); JSONArray ps = Render.active(d); int n = 0, t = 0;
          for (int i = 0; i < ps.length(); i++) { JSONObject p = ps.getJSONObject(i); if (p.optBoolean("rest")) continue; t++; if (p.optDouble("logged") >= p.optDouble("target", 1)) n++; }
          big(cv, area.left, area.top + area.height() * .55f, n + "/" + t, Math.min(area.height() * .5f, 44 * s), INK);
          float x = area.left, cy = area.bottom - 8 * s;
          for (int i = 0; i < ps.length() && x < area.right - 14 * s; i++) { JSONObject p = ps.getJSONObject(i); if (p.optBoolean("rest")) continue;
            boolean done = p.optDouble("logged") >= p.optDouble("target", 1);
            Paint c = Render.paint(Render.col(p)); if (!done) { c.setStyle(Paint.Style.STROKE); c.setStrokeWidth(2 * s); }
            cv.drawCircle(x + 7 * s, cy, 6 * s, c); x += 18 * s; } } break;
        case "streaks": { title(cv, s, "Current streaks"); JSONArray ps = Render.active(d); JSONArray rows = new JSONArray(); int m = 1;
          for (int i = 0; i < ps.length(); i++) m = Math.max(m, ps.getJSONObject(i).optInt("streak"));
          for (int i = 0; i < ps.length(); i++) { JSONObject p = ps.getJSONObject(i); rows.put(row(p.optString("name"), p.optString("color"), p.optInt("streak"), m, "🔥" + p.optInt("streak"))); }
          hbars(cv, area, rows, s); } break;
        case "best": title(cv, s, "Best streak ever");
          big(cv, area.left, area.top + area.height() * .55f, a.optInt("best") + "", Math.min(area.height() * .55f, 48 * s), NEON);
          sub(cv, area.left, area.bottom - 4 * s, a.optInt("best") == 1 ? "day · " + a.optString("bestName") : "days · " + a.optString("bestName"), s, area.width()); break;
        case "heat30": { title(cv, s, "Last 30 days"); JSONArray r = a.optJSONArray("r30"); int cols = 15, rws = 2;
          float cell = Math.min(area.width() / cols, area.height() / rws) - 3 * s;
          float ox = area.left + (area.width() - cols * (cell + 3 * s)) / 2, oy = area.top + (area.height() - rws * (cell + 3 * s)) / 2;
          for (int i = 0; i < 30; i++) { double v = r == null ? -1 : r.optDouble(i, -1);
            float x = ox + (i % cols) * (cell + 3 * s), y = oy + (i / cols) * (cell + 3 * s);
            Paint f = Render.paint(v < 0 ? 0xFF14161E : Color.argb((int) (40 + 215 * v), 0x22, 0xE4, 0xFF));
            cv.drawRoundRect(new RectF(x, y, x + cell, y + cell), 3 * s, 3 * s, f); } } break;
        case "trend": { title(cv, s, "Finish rate, 14 days"); JSONArray r = a.optJSONArray("r30"); double[] v = new double[14];
          for (int i = 0; i < 14; i++) v[i] = r == null ? -1 : r.optDouble(16 + i, -1); line(cv, area, v, s); } break;
        case "weekmin": { title(cv, s, "This week"); JSONArray r = a.optJSONArray("weekMin"); double[] v = new double[7];
          for (int i = 0; i < 7; i++) v[i] = r.optDouble(i); vbars(cv, area, v, Render.D, s); } break;
        case "weeks8": { title(cv, s, "Hours per week"); JSONArray r = a.optJSONArray("weeks8"); double[] v = new double[r.length()]; String[] l = new String[r.length()];
          for (int i = 0; i < r.length(); i++) { v[i] = r.getJSONObject(i).optDouble("v"); l[i] = r.getJSONObject(i).optString("l"); } vbars(cv, area, v, l, s); } break;
        case "weekdays": { title(cv, s, "Strongest weekdays"); JSONArray r = a.optJSONArray("weekdays"); double[] v = new double[7];
          for (int i = 0; i < 7; i++) v[i] = r.optDouble(i); vbars(cv, area, v, Render.D, s); } break;
        case "timeby": { title(cv, s, "Time per project"); JSONArray r = a.optJSONArray("timeBy"); JSONArray rows = new JSONArray(); double m = 1;
          for (int i = 0; i < r.length(); i++) m = Math.max(m, r.getJSONObject(i).optDouble("v"));
          for (int i = 0; i < r.length(); i++) { JSONObject x = r.getJSONObject(i); rows.put(row(x.optString("name"), x.optString("color"), x.optDouble("v"), m, mins(x.optDouble("v")))); }
          hbars(cv, area, rows, s); } break;
        case "tasks": { title(cv, s, "Tasks done"); JSONArray r = a.optJSONArray("tasks"); JSONArray rows = new JSONArray();
          for (int i = 0; i < r.length(); i++) { JSONObject x = r.getJSONObject(i); rows.put(row(x.optString("name"), x.optString("color"), x.optDouble("done"), Math.max(1, x.optDouble("tot")), x.optInt("done") + "/" + x.optInt("tot"))); }
          hbars(cv, area, rows, s); } break;
        case "countdown": { title(cv, s, "Days to deadline"); JSONArray r = a.optJSONArray("deadlines"); JSONArray rows = new JSONArray();
          for (int i = 0; i < r.length(); i++) { JSONObject x = r.getJSONObject(i); rows.put(row(x.optString("name"), x.optString("color"), x.optDouble("tot") - x.optDouble("left"), Math.max(1, x.optDouble("tot")), x.optInt("left") + "d")); }
          hbars(cv, area, rows, s); } break;
        case "nextdl": { title(cv, s, "Next deadline"); JSONArray r = a.optJSONArray("deadlines");
          if (r.length() == 0) { sub(cv, area.left, area.centerY(), "None ahead", s, area.width()); break; }
          JSONObject x = r.getJSONObject(0);
          big(cv, area.left, area.top + area.height() * .55f, x.optInt("left") + "d", Math.min(area.height() * .55f, 48 * s), Render.col(x));
          sub(cv, area.left, area.bottom - 4 * s, x.optString("name"), s, area.width()); } break;
        case "pace": { title(cv, s, "Deadline pace"); JSONArray r = a.optJSONArray("pace"); int n = Math.min(r.length(), Math.max(1, (int) (area.height() / (20 * s))));
          float rh = area.height() / Math.max(1, n); TextPaint t = Render.text(INK, Math.min(13 * s, rh * .55f), false), tr = Render.text(INK, Math.min(13 * s, rh * .55f), true); tr.setTextAlign(Paint.Align.RIGHT);
          for (int i = 0; i < n; i++) { JSONObject x = r.getJSONObject(i); float cy = area.top + rh * i + rh / 2 - (t.descent() + t.ascent()) / 2;
            String tag = x.isNull("late") ? "–" : x.optInt("late") > 0 ? x.optInt("late") + "d late" : x.optInt("late") < 0 ? (-x.optInt("late")) + "d early" : "on time";
            tr.setColor(x.isNull("late") ? MUT : x.optInt("late") > 0 ? 0xFFFF5A5A : Render.col(x));
            float tw = tr.measureText(tag);
            cv.drawText(TextUtils.ellipsize(x.optString("name"), t, area.width() - tw - 8 * s, TextUtils.TruncateAt.END).toString(), area.left, cy, t);
            cv.drawText(tag, area.right, cy, tr); } } break;
        case "reps": { title(cv, s, "Repeatables today"); JSONArray ps = Render.active(d); float y = area.top; TextPaint t = Render.text(INK, 12.5f * s, true);
          for (int i = 0; i < ps.length() && y < area.bottom - 20 * s; i++) { JSONObject p = ps.getJSONObject(i); if (!"repeat".equals(p.optString("kind"))) continue;
            int tg = (int) p.optDouble("target", 1), c = (int) p.optDouble("logged");
            cv.drawText(p.optString("name") + "  " + c + "/" + tg, area.left, y + 12 * s, t);
            float r = Math.min(7 * s, (area.width() / tg) / 2 - 2 * s);
            for (int j = 0; j < tg; j++) { Paint pt = Render.paint(Render.col(p)); if (j >= c) { pt.setStyle(Paint.Style.STROKE); pt.setStrokeWidth(2 * s); }
              cv.drawCircle(area.left + r + j * (2 * r + 4 * s), y + 24 * s, r, pt); }
            y += 38 * s; }
          if (y == area.top) sub(cv, area.left, area.centerY(), "No repeatable projects", s, area.width()); } break;
        case "hours": title(cv, s, "Total time");
          big(cv, area.left, area.top + area.height() * .55f, mins(a.optDouble("totalMin")), Math.min(area.height() * .45f, 36 * s), INK);
          sub(cv, area.left, area.bottom - 4 * s, a.optInt("sessions") + " sessions", s, area.width()); break;
        case "month": title(cv, s, a.optString("monthName", "This month"));
          big(cv, area.left, area.top + area.height() * .55f, mins(a.optDouble("monthMin")), Math.min(area.height() * .45f, 36 * s), INK);
          sub(cv, area.left, area.bottom - 4 * s, a.optInt("monthDays") + " active days", s, area.width()); break;
        case "consist": { title(cv, s, "Consistency, 30d"); JSONArray c = a.optJSONArray("consist"); double v = c.optDouble(1) > 0 ? c.optDouble(0) / c.optDouble(1) : 0;
          float r = Math.min(area.width(), area.height()) / 2 - 6 * s; Render.ring(cv, area.centerX(), area.centerY(), r, Math.max(6 * s, r * .2f), (float) v, NEON, pct(v), r * .45f); } break;
        case "floor": { title(cv, s, "Floor met this week"); JSONArray c = a.optJSONArray("floor");
          big(cv, area.left, area.top + area.height() * .55f, c.optInt(0) + "/" + c.optInt(1), Math.min(area.height() * .5f, 40 * s), INK);
          bar(cv, area.left, area.bottom - 8 * s, area.width(), c.optDouble(1) > 0 ? c.optDouble(0) / c.optDouble(1) : 0, NEON, s); } break;
        case "score": { title(cv, s, "Productivity score"); String v = a.isNull("score") ? "–" : a.optInt("score") + "";
          big(cv, area.left, area.top + area.height() * .55f, v, Math.min(area.height() * .55f, 48 * s), NEON);
          bar(cv, area.left, area.bottom - 8 * s, area.width(), a.optDouble("score", 0) / 100, NEON, s); } break;
        case "focus": { title(cv, s, "Average focus, 14d"); String v = a.isNull("focus") ? "–" : String.format(Locale.US, "%.1f", a.optDouble("focus"));
          big(cv, area.left, area.top + area.height() * .55f, v + "/5", Math.min(area.height() * .5f, 40 * s), INK);
          int f = (int) Math.round(a.optDouble("focus", 0)); float bw = (area.width() - 16 * s) / 5;
          for (int i = 0; i < 5; i++) cv.drawRoundRect(new RectF(area.left + i * (bw + 4 * s), area.bottom - 12 * s, area.left + i * (bw + 4 * s) + bw, area.bottom - 4 * s), 3 * s, 3 * s, Render.paint(i < f ? NEON : 0xFF262A36)); } break;
        case "next": { title(cv, s, "Your next step"); JSONObject n = a.optJSONObject("next");
          if (n == null) { sub(cv, area.left, area.centerY(), "Log a session to see it", s, area.width()); break; }
          TextPaint t = Render.text(INK, 15 * s, true);
          StaticLayout sl = StaticLayout.Builder.obtain("“" + n.optString("text") + "”", 0, n.optString("text").length() + 2, t, (int) area.width())
              .setMaxLines(Math.max(1, (int) ((area.height() - 18 * s) / (19 * s)))).setEllipsize(TextUtils.TruncateAt.END).setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
          cv.save(); cv.translate(area.left, area.top); sl.draw(cv); cv.restore();
          sub(cv, area.left, area.bottom - 2 * s, n.optString("name") + " · " + n.optString("date"), s, area.width()); } break;
        case "rings": { title(cv, s, "Projects today"); JSONArray ps = Render.active(d); int n = ps.length(); if (n == 0) break;
          int cols = Math.min(n, Math.max(1, (int) (area.width() / (64 * s)))); int rws = (int) Math.ceil(n / (double) cols);
          float cw = area.width() / cols, ch = area.height() / rws; float r = Math.min(cw, ch - 14 * s) / 2 - 4 * s;
          TextPaint t = Render.text(MUT, 10.5f * s, false); t.setTextAlign(Paint.Align.CENTER);
          for (int i = 0; i < n; i++) { JSONObject p = ps.getJSONObject(i); float cx = area.left + cw * (i % cols) + cw / 2, cy = area.top + ch * (i / cols) + r + 2 * s;
            double v = p.optBoolean("rest") ? 0 : Math.min(1, p.optDouble("logged") / Math.max(1, p.optDouble("target", 1)));
            Render.ring(cv, cx, cy, r, Math.max(3 * s, r * .22f), (float) v, Render.col(p), pct(v), r * .42f);
            cv.drawText(TextUtils.ellipsize(p.optString("name"), t, cw - 4 * s, TextUtils.TruncateAt.END).toString(), cx, cy + r + 12 * s, t); } } break;
        default: Render.empty(cv, w, h, s, "Waddle");
      }
    } catch (Exception e) { Render.empty(cv, w, h, s, "Open Waddle to refresh"); }
    return b;
  }

  static String pct(double v) { return Math.round(v * 100) + "%"; }
  static String mins(double v) { int m = (int) Math.round(v); return m < 60 ? m + "m" : (m / 60) + "h" + (m % 60 > 0 ? " " + (m % 60) + "m" : ""); }
  static JSONObject row(String n, String c, double v, double m, String t) throws Exception { return new JSONObject().put("n", n).put("c", c).put("v", v).put("m", m).put("t", t); }

  static void title(Canvas cv, float s, String t) { cv.drawText(t, 12 * s, 12 * s + 12 * s, Render.text(MUT, 12 * s, true)); }
  static void big(Canvas cv, float x, float y, String t, float size, int c) { cv.drawText(t, x, y, Render.text(c, size, true)); }
  static void sub(Canvas cv, float x, float y, String t, float s, float maxW) {
    TextPaint p = Render.text(MUT, 12 * s, false);
    cv.drawText(TextUtils.ellipsize(t, p, maxW, TextUtils.TruncateAt.END).toString(), x, y, p);
  }
  static void bar(Canvas cv, float x, float y, float w, double v, int c, float s) {
    cv.drawRoundRect(new RectF(x, y - 4 * s, x + w, y + 4 * s), 4 * s, 4 * s, Render.paint(0xFF262A36));
    if (v > 0) cv.drawRoundRect(new RectF(x, y - 4 * s, x + (float) (w * Math.min(1, v)), y + 4 * s), 4 * s, 4 * s, Render.paint(c));
  }
  static int color(String c) { try { return Color.parseColor(c); } catch (Exception e) { return NEON; } }

  static void hbars(Canvas cv, RectF a, JSONArray rows, float s) throws Exception {
    if (rows.length() == 0) { sub(cv, a.left, a.centerY(), "Nothing yet", s, a.width()); return; }
    int n = Math.min(rows.length(), Math.max(1, (int) (a.height() / (18 * s))));
    float rh = a.height() / n, lw = Math.min(a.width() * .32f, 96 * s), tw = 50 * s;
    TextPaint l = Render.text(INK, Math.min(12.5f * s, rh * .6f), false), t = Render.text(MUT, Math.min(12 * s, rh * .6f), false);
    t.setTextAlign(Paint.Align.RIGHT);
    for (int i = 0; i < n; i++) {
      JSONObject r = rows.getJSONObject(i); float cy = a.top + rh * i + rh / 2, base = cy - (l.descent() + l.ascent()) / 2;
      cv.drawText(TextUtils.ellipsize(r.optString("n"), l, lw - 6 * s, TextUtils.TruncateAt.END).toString(), a.left, base, l);
      bar(cv, a.left + lw, cy, a.width() - lw - tw, r.optDouble("v") / Math.max(1e-9, r.optDouble("m", 1)), color(r.optString("c")), s);
      cv.drawText(r.optString("t"), a.right, base, t);
    }
  }

  static void vbars(Canvas cv, RectF a, double[] v, String[] lab, float s) {
    double m = 1; for (double x : v) m = Math.max(m, x);
    float lh = 14 * s, bw = a.width() / v.length;
    TextPaint t = Render.text(MUT, 10.5f * s, false); t.setTextAlign(Paint.Align.CENTER);
    for (int i = 0; i < v.length; i++) {
      float hgt = (float) ((a.height() - lh - 2 * s) * v[i] / m), x = a.left + bw * i + 2 * s;
      cv.drawRoundRect(new RectF(x, a.bottom - lh - Math.max(3 * s, hgt), x + bw - 4 * s, a.bottom - lh), 3 * s, 3 * s, Render.paint(v[i] > 0 ? NEON : 0xFF262A36));
      cv.drawText(lab[i], x + (bw - 4 * s) / 2, a.bottom - 2 * s, t);
    }
  }

  static void line(Canvas cv, RectF a, double[] v, float s) {
    Paint g = Render.paint(0xFF262A36); g.setStrokeWidth(1 * s);
    for (int i = 0; i <= 2; i++) { float y = a.top + a.height() * i / 2; cv.drawLine(a.left, y, a.right, y, g); }
    Path p = new Path(); boolean pen = false; float lx = 0, ly = 0;
    for (int i = 0; i < v.length; i++) {
      if (v[i] < 0) { pen = false; continue; }
      float x = a.left + a.width() * i / (v.length - 1), y = a.bottom - (float) (a.height() * v[i]);
      if (pen) p.lineTo(x, y); else p.moveTo(x, y); pen = true; lx = x; ly = y;
    }
    Paint st = Render.paint(NEON); st.setStyle(Paint.Style.STROKE); st.setStrokeWidth(2.5f * s); st.setStrokeJoin(Paint.Join.ROUND); st.setStrokeCap(Paint.Cap.ROUND);
    cv.drawPath(p, st);
    if (lx > 0) cv.drawCircle(lx, ly, 4 * s, Render.paint(NEON));
  }
}
