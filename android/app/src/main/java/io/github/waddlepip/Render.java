package io.github.waddlepip;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.text.TextPaint;
import org.json.JSONArray;
import org.json.JSONObject;

/** Draws the widgets as bitmaps: true black, white text, one neon colour per project. */
final class Render {
  private Render() {}
  static final int BG = 0xFF07080C, LINE = 0xFF262A36, INK = Color.WHITE, MUT = 0xFFA9AFC2, NEON = 0xFF22E4FF;
  static final String[] D = {"M", "T", "W", "T", "F", "S", "S"};

  static int col(JSONObject p) {
    try { return Color.parseColor(p.optString("color", "#22e4ff")); } catch (Exception e) { return NEON; }
  }

  static Paint paint(int c) { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(c); return p; }

  static TextPaint text(int c, float size, boolean bold) {
    TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    t.setColor(c); t.setTextSize(size); t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
    return t;
  }

  static Canvas frame(Bitmap b, float s) {
    Canvas cv = new Canvas(b);
    RectF r = new RectF(2 * s, 2 * s, b.getWidth() - 2 * s, b.getHeight() - 2 * s);
    cv.drawRoundRect(r, 16 * s, 16 * s, paint(BG));
    Paint o = paint(0x7722E4FF); o.setStyle(Paint.Style.STROKE); o.setStrokeWidth(1.5f * s);
    cv.drawRoundRect(r, 16 * s, 16 * s, o);
    return cv;
  }

  static void ring(Canvas cv, float cx, float cy, float r, float sw, float v, int c, String label, float ts) {
    Paint base = paint(Color.argb(55, Color.red(c), Color.green(c), Color.blue(c)));
    base.setStyle(Paint.Style.STROKE); base.setStrokeWidth(sw);
    RectF o = new RectF(cx - r, cy - r, cx + r, cy + r);
    cv.drawOval(o, base);
    if (v > 0) {
      Paint glow = paint(c); glow.setStyle(Paint.Style.STROKE); glow.setStrokeWidth(sw); glow.setStrokeCap(Paint.Cap.ROUND);
      glow.setMaskFilter(new BlurMaskFilter(sw * 0.9f, BlurMaskFilter.Blur.NORMAL)); glow.setAlpha(150);
      cv.drawArc(o, -90, 360 * Math.min(1, v), false, glow);
      Paint f = paint(c); f.setStyle(Paint.Style.STROKE); f.setStrokeWidth(sw); f.setStrokeCap(Paint.Cap.ROUND);
      cv.drawArc(o, -90, 360 * Math.min(1, v), false, f);
    }
    if (label != null) {
      TextPaint t = text(INK, ts, true); t.setTextAlign(Paint.Align.CENTER);
      cv.drawText(label, cx, cy - (t.descent() + t.ascent()) / 2, t);
    }
  }

  static String amt(JSONObject p, double v) {
    if ("repeat".equals(p.optString("kind"))) return Math.round(v) + "×";
    int m = (int) Math.round(v);
    if (m < 60) return m + "m";
    return (m / 60) + "h" + (m % 60 > 0 ? " " + (m % 60) + "m" : "");
  }

  static JSONArray active(JSONObject d) {
    JSONArray out = new JSONArray();
    JSONArray ps = d.optJSONArray("projects");
    if (ps != null) for (int i = 0; i < ps.length(); i++) { JSONObject p = ps.optJSONObject(i); if (p != null && p.optBoolean("active", true)) out.put(p); }
    return out;
  }

  static void empty(Canvas cv, int w, int h, float s, String msg) {
    TextPaint t = text(MUT, 14 * s, false); t.setTextAlign(Paint.Align.CENTER);
    cv.drawText(msg, w / 2f, h / 2f, t);
  }

  static Bitmap today(JSONObject d, int w, int h, float s) {
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    Canvas cv = frame(b, s);
    JSONArray ps = active(d);
    if (ps.length() == 0) { empty(cv, w, h, s, "Open Waddle to load your projects"); return b; }
    float pad = 14 * s;
    float rr = Math.min(h / 2f - pad - 6 * s, w * 0.17f);
    ring(cv, pad + rr + 4 * s, h / 2f, rr, Math.max(6 * s, rr * 0.18f), (float) d.optDouble("overall", 0), NEON,
        Math.round(d.optDouble("overall", 0) * 100) + "%", rr * 0.48f);
    float x0 = pad + 2 * rr + 20 * s, avail = w - x0 - pad;
    int rows = Math.min(ps.length(), Math.max(1, (int) ((h - 2 * pad) / (24 * s))));
    float rowH = (h - 2 * pad) / rows;
    TextPaint name = text(INK, Math.min(14 * s, rowH * 0.5f), true), sub = text(MUT, Math.min(12.5f * s, rowH * 0.42f), false);
    for (int i = 0; i < rows; i++) {
      JSONObject p = ps.optJSONObject(i);
      int c = col(p);
      float cy = pad + rowH * i + rowH / 2;
      float mr = Math.min(rowH * 0.36f, 10 * s);
      boolean rest = p.optBoolean("rest");
      double t = Math.max(1, p.optDouble("target", 1)), l = p.optDouble("logged", 0);
      ring(cv, x0 + mr, cy, mr, Math.max(2.5f * s, mr * 0.32f), rest ? 0 : (float) Math.min(1, l / t), c, null, 0);
      String right = rest ? "rest" : amt(p, l) + "/" + amt(p, t);
      String streak = "🔥" + p.optInt("streak", 0);
      float rw = sub.measureText(right + "  " + streak);
      float nx = x0 + 2 * mr + 8 * s;
      CharSequence n = TextUtils.ellipsize(p.optString("name"), name, Math.max(10, avail - (nx - x0) - rw - 6 * s), TextUtils.TruncateAt.END);
      cv.drawText(n.toString(), nx, cy - (name.descent() + name.ascent()) / 2, name);
      sub.setTextAlign(Paint.Align.RIGHT);
      cv.drawText(right + "  " + streak, w - pad, cy - (sub.descent() + sub.ascent()) / 2, sub);
    }
    return b;
  }

  static Bitmap week(JSONObject d, int w, int h, float s) {
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    Canvas cv = frame(b, s);
    JSONArray ps = active(d);
    if (ps.length() == 0) { empty(cv, w, h, s, "Open Waddle to load your projects"); return b; }
    float pad = 14 * s, head = 18 * s;
    TextPaint title = text(INK, 13 * s, true);
    cv.drawText("This week", pad, pad + 11 * s, title);
    int rows = Math.min(ps.length(), Math.max(1, (int) ((h - 2 * pad - head) / (22 * s))));
    float rowH = (h - 2 * pad - head) / rows;
    float nameW = Math.min(w * 0.3f, 110 * s), streakW = 38 * s;
    float gx = pad + nameW + 6 * s, gw = w - gx - pad - streakW;
    float cell = Math.min(gw / 7f, rowH) - 3 * s;
    int wdToday = Store.weekday(d.optString("date", Store.today()));
    TextPaint dl = text(MUT, 10 * s, false); dl.setTextAlign(Paint.Align.CENTER);
    for (int k = 0; k < 7; k++) cv.drawText(D[k], gx + (gw / 7f) * k + cell / 2, pad + 11 * s, dl);
    TextPaint name = text(INK, Math.min(13 * s, rowH * 0.5f), true), sub = text(MUT, 12 * s, false);
    sub.setTextAlign(Paint.Align.RIGHT);
    for (int i = 0; i < rows; i++) {
      JSONObject p = ps.optJSONObject(i);
      int c = col(p);
      float top = pad + head + rowH * i, cy = top + rowH / 2;
      CharSequence n = TextUtils.ellipsize(p.optString("name"), name, nameW, TextUtils.TruncateAt.END);
      cv.drawText(n.toString(), pad, cy - (name.descent() + name.ascent()) / 2, name);
      JSONArray wk = p.optJSONArray("week");
      for (int k = 0; k < 7; k++) {
        double v = wk == null ? -1 : wk.optDouble(k, -1);
        float x = gx + (gw / 7f) * k;
        RectF r = new RectF(x, cy - cell / 2, x + cell, cy + cell / 2);
        Paint f = paint(v < 0 ? 0xFF14161E : Color.argb((int) (40 + 215 * v), Color.red(c), Color.green(c), Color.blue(c)));
        cv.drawRoundRect(r, 4 * s, 4 * s, f);
        if (k == wdToday) { Paint o = paint(INK); o.setStyle(Paint.Style.STROKE); o.setStrokeWidth(1.5f * s); cv.drawRoundRect(r, 4 * s, 4 * s, o); }
      }
      cv.drawText("🔥" + p.optInt("streak", 0), w - pad, cy - (sub.descent() + sub.ascent()) / 2, sub);
    }
    return b;
  }
}
