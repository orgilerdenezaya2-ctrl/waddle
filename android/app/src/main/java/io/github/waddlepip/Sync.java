package io.github.waddlepip;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Refreshes today's logged amounts straight from Firestore, so widgets and reminders stay current. */
final class Sync {
  private Sync() {}

  static void run(Context c) {
    JSONObject d = Store.data(c);
    JSONArray ps = d.optJSONArray("projects");
    if (ps == null) return;
    String td = Store.today();
    boolean newDay = !td.equals(d.optString("date"));
    int wd = Store.weekday(td);
    try {
      if (newDay) {
        if (wd == 0 || !sameWeek(d.optString("date"), td)) {
          for (int i = 0; i < ps.length(); i++) ps.getJSONObject(i).put("week", new JSONArray("[-1,-1,-1,-1,-1,-1,-1]"));
        }
        for (int i = 0; i < ps.length(); i++) {
          JSONObject p = ps.getJSONObject(i);
          p.put("logged", 0);
          JSONArray rd = p.optJSONArray("restDays");
          boolean rest = false;
          if (rd != null) for (int k = 0; k < rd.length(); k++) if (rd.optInt(k) == wd) rest = true;
          p.put("rest", rest);
          p.put("active", td.compareTo(p.optString("start")) >= 0 && td.compareTo(p.optString("deadline")) <= 0);
        }
        d.put("date", td);
      }
      Map<String, Double> got = fetch(c, d, td);
      if (got != null) {
        for (int i = 0; i < ps.length(); i++) {
          JSONObject p = ps.getJSONObject(i);
          Double v = got.get(p.optString("id"));
          p.put("logged", v == null ? 0 : v);
        }
      }
      double sum = 0; int n = 0;
      for (int i = 0; i < ps.length(); i++) {
        JSONObject p = ps.getJSONObject(i);
        double t = Math.max(1, p.optDouble("target", 1));
        double r = Math.min(1, p.optDouble("logged", 0) / t);
        JSONArray w = p.optJSONArray("week");
        if (w != null && !p.optBoolean("rest") && p.optBoolean("active", true)) w.put(wd, r);
        if (p.optBoolean("active", true) && !p.optBoolean("rest")) { sum += r; n++; }
      }
      d.put("overall", n > 0 ? sum / n : 0);
      Store.save(c, d);
    } catch (Exception ignored) { }
  }

  private static boolean sameWeek(String a, String b) {
    if (a == null || a.length() < 10) return false;
    try {
      java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
      long da = f.parse(a).getTime(), db = f.parse(b).getTime();
      long days = Math.round((db - da) / 864e5);
      return days >= 0 && days < 7 && Store.weekday(b) >= Store.weekday(a);
    } catch (Exception e) { return false; }
  }

  private static Map<String, Double> fetch(Context c, JSONObject d, String td) {
    String key = d.optString("apiKey"), rt = Store.prefs(c).getString("rt", d.optString("refreshToken")),
        uid = d.optString("uid"), proj = d.optString("projectId");
    if (key.isEmpty() || rt == null || rt.isEmpty() || uid.isEmpty() || proj.isEmpty()) return null;
    try {
      String body = "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(rt, "UTF-8");
      JSONObject tok = new JSONObject(post("https://securetoken.googleapis.com/v1/token?key=" + key, body, "application/x-www-form-urlencoded", null));
      String idt = tok.getString("id_token");
      String nrt = tok.optString("refresh_token", rt);
      Store.prefs(c).edit().putString("rt", nrt).apply();
      JSONObject q = new JSONObject().put("structuredQuery", new JSONObject()
          .put("from", new JSONArray().put(new JSONObject().put("collectionId", "docs")))
          .put("where", new JSONObject().put("fieldFilter", new JSONObject()
              .put("field", new JSONObject().put("fieldPath", "date"))
              .put("op", "EQUAL")
              .put("value", new JSONObject().put("stringValue", td)))));
      String url = "https://firestore.googleapis.com/v1/projects/" + proj + "/databases/(default)/documents/users/" + uid + ":runQuery";
      JSONArray res = new JSONArray(post(url, q.toString(), "application/json", idt));
      Map<String, Double> m = new HashMap<>();
      for (int i = 0; i < res.length(); i++) {
        JSONObject doc = res.getJSONObject(i).optJSONObject("document");
        if (doc == null) continue;
        String name = doc.optString("name");
        String id = name.substring(name.lastIndexOf('/') + 1);
        JSONObject f = doc.optJSONObject("fields");
        if (f == null) continue;
        if (id.startsWith("s-")) {
          String pid = f.optJSONObject("pid") != null ? f.getJSONObject("pid").optString("stringValue") : "";
          m.put(pid, m.getOrDefault(pid, 0.0) + num(f.optJSONObject("minutes")));
        } else if (id.startsWith("c-") && f.optJSONObject("counts") != null) {
          JSONObject cf = f.getJSONObject("counts").optJSONObject("mapValue");
          JSONObject cm = cf == null ? null : cf.optJSONObject("fields");
          if (cm == null) continue;
          for (Iterator<String> it = cm.keys(); it.hasNext(); ) {
            String pid = it.next();
            m.put(pid, m.getOrDefault(pid, 0.0) + num(cm.optJSONObject(pid)));
          }
        }
      }
      return m;
    } catch (Exception e) { return null; }
  }

  private static double num(JSONObject v) {
    if (v == null) return 0;
    if (v.has("integerValue")) return Double.parseDouble(v.optString("integerValue", "0"));
    return v.optDouble("doubleValue", 0);
  }

  private static String post(String url, String body, String type, String bearer) throws Exception {
    HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
    h.setConnectTimeout(15000); h.setReadTimeout(15000);
    h.setRequestMethod("POST"); h.setDoOutput(true);
    h.setRequestProperty("Content-Type", type);
    if (bearer != null) h.setRequestProperty("Authorization", "Bearer " + bearer);
    try (OutputStream o = h.getOutputStream()) { o.write(body.getBytes("UTF-8")); }
    int code = h.getResponseCode();
    InputStream in = code < 400 ? h.getInputStream() : h.getErrorStream();
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    byte[] buf = new byte[8192]; int r;
    while (in != null && (r = in.read(buf)) > 0) b.write(buf, 0, r);
    if (code >= 400) throw new Exception("HTTP " + code);
    return b.toString("UTF-8");
  }
}
